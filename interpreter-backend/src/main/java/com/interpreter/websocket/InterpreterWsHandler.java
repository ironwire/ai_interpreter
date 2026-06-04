package com.interpreter.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interpreter.asr.AsrResult;
import com.interpreter.asr.IflytekAsrSession;
import com.interpreter.config.IflytekConfig;
import com.interpreter.translation.BaiduTranslationService;
import com.interpreter.websocket.message.ServerMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 主 WebSocket Handler
 *
 * 职责：
 *   1. 管理客户端 Session 生命周期
 *   2. 将收到的二进制音频帧转发给对应的 IflytekAsrSession
 *   3. 接收 ASR 回调，按结果类型推送 partial / transcript
 *   4. 对 final transcript 异步触发翻译，完成后推送 translation
 */
@Slf4j
@Component
public class InterpreterWsHandler extends BinaryWebSocketHandler {

    @Autowired
    private IflytekConfig iflytekConfig;

    @Autowired
    private BaiduTranslationService translationService;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // clientSessionId → IflytekAsrSession
    // ConcurrentHashMap 保证多客户端并发安全
    private final Map<String, IflytekAsrSession> sessionRegistry
            = new ConcurrentHashMap<>();

    // ── 连接建立 ────────────────────────────────────────────

    @Override
    public void afterConnectionEstablished(WebSocketSession clientSession) {
        String sid = clientSession.getId();
        log.info("[{}] 客户端连接建立", sid);

        // 为每个客户端创建独立的讯飞 ASR 会话
        IflytekAsrSession asrSession = new IflytekAsrSession(
                iflytekConfig.getAppId(),
                iflytekConfig.getApiKey(),
                iflytekConfig.getApiSecret(),
                // ASR 结果回调：在这里处理转写结果
                (AsrResult result) -> handleAsrResult(clientSession, result)
        );
        sessionRegistry.put(sid, asrSession);
    }

    // ── 接收音频帧（核心数据通道）───────────────────────────

    @Override
    protected void handleBinaryMessage(WebSocketSession clientSession,
                                       BinaryMessage message) {
        IflytekAsrSession asr = sessionRegistry.get(clientSession.getId());
        if (asr == null) return;
        asr.sendAudio(message.getPayload().array());
    }

    // ── 接收控制指令 ────────────────────────────────────────

    /**
     * 客户端发来的 JSON 控制指令格式：
     *   {"action":"start","lang":"zh"}  - 开始新一段识别，lang 指明语言（zh/en）
     *   {"action":"end"}                - 当前段落结束，发送结束帧
     *   {"action":"reset"}              - 重置 ASR Session（保留当前语言）
     */
    @Override
    protected void handleTextMessage(WebSocketSession clientSession,
                                     TextMessage message) {
        String sid = clientSession.getId();
        try {
            Map<Object, ?> payload = MAPPER.readValue(message.getPayload(), Map.class);
            String action = (String) payload.get("action");
            IflytekAsrSession asr = sessionRegistry.get(sid);
            if (asr == null) return;

            switch (action) {
                case "start" -> {
                    Object langVal = payload.get("lang");
                    String lang = langVal != null ? langVal.toString() : "zh";
                    asr.setLanguage(lang);
                    asr.reset();
                }
                case "end"   -> asr.endUtterance();
                case "reset" -> asr.reset();
                default      -> log.warn("[{}] 未知指令: {}", sid, action);
            }
        } catch (Exception e) {
            log.error("[{}] 解析控制指令失败: {}", sid, message.getPayload(), e);
            sendMessage(clientSession, ServerMessage.error("指令解析失败: " + e.getMessage()));
        }
    }

    // ── 连接关闭 ────────────────────────────────────────────

    @Override
    public void afterConnectionClosed(WebSocketSession clientSession,
                                      CloseStatus status) {
        String sid = clientSession.getId();
        log.info("[{}] 客户端连接关闭: {}", sid, status);
        IflytekAsrSession asr = sessionRegistry.remove(sid);
        if (asr != null) asr.close();
    }

    @Override
    public void handleTransportError(WebSocketSession clientSession,
                                     Throwable exception) {
        log.error("[{}] WebSocket 传输异常", clientSession.getId(), exception);
        afterConnectionClosed(clientSession, CloseStatus.SERVER_ERROR);
    }

    // ── ASR 结果处理（由 IflytekAsrSession 回调）────────────

    private void handleAsrResult(WebSocketSession clientSession, AsrResult result) {
        if (!clientSession.isOpen()) return;

        IflytekAsrSession asr = sessionRegistry.get(clientSession.getId());
        if (asr == null) return;

        String segmentId = asr.getSegmentId();
        String srcLang   = asr.getLanguage();              // "zh" 或 "en"
        String dstLang   = "zh".equals(srcLang) ? "en" : "zh";
        String text      = result.getText();

        if (!result.isFinal()) {
            // 中间结果：推送 asr_partial，前端用于实时字幕显示
            sendMessage(clientSession, ServerMessage.asrPartial(segmentId, srcLang, text));
        } else {
            // 最终结果：先推送 asr_final，再异步触发翻译
            sendMessage(clientSession, ServerMessage.asrFinal(segmentId, srcLang, text));

            translationService.translateAsync(text, srcLang)
                    .thenAccept(translated ->
                        sendMessage(clientSession,
                            ServerMessage.translation(segmentId, srcLang, dstLang, text, translated))
                    )
                    .exceptionally(ex -> {
                        log.error("[{}] 翻译失败 segmentId={}", clientSession.getId(), segmentId, ex);
                        sendMessage(clientSession,
                            ServerMessage.error("翻译失败: " + ex.getMessage()));
                        return null;
                    });
        }
    }

    // ── 工具方法：线程安全地向客户端发送 JSON ────────────────

    private void sendMessage(WebSocketSession session, ServerMessage msg) {
        if (!session.isOpen()) return;
        try {
            String json = MAPPER.writeValueAsString(msg);
            // synchronized 防止多线程（ASR回调线程 vs 翻译回调线程）并发写同一 session
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException e) {
            log.error("[{}] 消息发送失败", session.getId(), e);
        }
    }
}
