package com.interpreter.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.interpreter.asr.AsrResult;
import com.interpreter.asr.IflytekAsrSession;
import com.interpreter.config.IflytekConfig;
import com.interpreter.llm.ChatLlmService;
import com.interpreter.llm.ChatTurn;
import com.interpreter.llm.PracticeFeedback;
import com.interpreter.llm.PracticePromptBuilder;
import com.interpreter.practice.PracticeSession;
import com.interpreter.websocket.message.ServerMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 陪练 WebSocket Handler  (/ws/practice)
 *
 * 与传译类似，但每个 asr_final 不走翻译，而是交给 ChatLlmService 产出
 * {reply, correction, note}，再以 ai_reply 消息推回前端。
 *
 * 客户端控制指令：
 *   {"action":"start", "mode":..., "topic":..., "persona":..., "level":...}
 *   {"action":"end"}            录音结束 → 触发 ASR 收尾 → LLM
 *   {"action":"reset"}          取消本段，不送 LLM
 *   {"action":"next_topic"}     清空对话历史，让 AI 重新开场
 *   {"action":"hint"}           不录音，让 LLM 直接给一句中文提示
 */
@Slf4j
@Component
public class PracticeWsHandler extends BinaryWebSocketHandler {

    @Autowired private IflytekConfig iflytekConfig;
    @Autowired private ChatLlmService chatLlmService;

    @Value("${practice.history-turns:6}")
    private int historyTurns;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Map<String, PracticeSession> registry = new ConcurrentHashMap<>();

    // ── 连接建立 ────────────────────────────────────────────

    @Override
    public void afterConnectionEstablished(WebSocketSession clientSession) {
        String sid = clientSession.getId();
        log.info("[practice {}] 客户端连接建立", sid);

        IflytekAsrSession asr = new IflytekAsrSession(
                iflytekConfig.getAppId(),
                iflytekConfig.getApiKey(),
                iflytekConfig.getApiSecret(),
                (AsrResult result) -> handleAsrResult(clientSession, result)
        );
        // 陪练用户始终说英文
        asr.setLanguage("en");
        registry.put(sid, new PracticeSession(asr, historyTurns));
    }

    // ── 二进制：PCM 音频帧 ──────────────────────────────────

    @Override
    protected void handleBinaryMessage(WebSocketSession clientSession,
                                       BinaryMessage message) {
        PracticeSession ps = registry.get(clientSession.getId());
        if (ps == null) return;
        ps.getAsr().sendAudio(message.getPayload().array());
    }

    // ── 文本：控制指令 ──────────────────────────────────────

    @Override
    protected void handleTextMessage(WebSocketSession clientSession,
                                     TextMessage message) {
        String sid = clientSession.getId();
        PracticeSession ps = registry.get(sid);
        if (ps == null) return;

        try {
            Map<?, ?> payload = MAPPER.readValue(message.getPayload(), Map.class);
            String action = String.valueOf(payload.get("action"));
            switch (action) {
                case "start" -> {
                    ps.configure(
                            asString(payload.get("persona"), "alex"),
                            asString(payload.get("level"),   "intermediate"),
                            asString(payload.get("mode"),    "free"),
                            asString(payload.get("topic"),   "")
                    );
                    ps.getAsr().setLanguage("en");
                    ps.getAsr().reset();
                    // 主动让 AI 先打招呼起话题
                    runKickoff(clientSession, ps);
                }
                case "end"        -> ps.getAsr().endUtterance();
                case "reset"      -> ps.getAsr().reset();
                case "next_topic" -> {
                    ps.resetDialogue();
                    ps.getAsr().reset();
                    runKickoff(clientSession, ps);
                }
                case "hint"       -> runHint(clientSession, ps);
                default           -> log.warn("[practice {}] 未知指令: {}", sid, action);
            }
        } catch (Exception e) {
            log.error("[practice {}] 指令解析失败: {}", sid, message.getPayload(), e);
            sendMessage(clientSession, ServerMessage.error("指令解析失败: " + e.getMessage()));
        }
    }

    // ── 连接关闭 ────────────────────────────────────────────

    @Override
    public void afterConnectionClosed(WebSocketSession clientSession, CloseStatus status) {
        String sid = clientSession.getId();
        log.info("[practice {}] 连接关闭: {}", sid, status);
        PracticeSession ps = registry.remove(sid);
        if (ps != null) ps.getAsr().close();
    }

    @Override
    public void handleTransportError(WebSocketSession clientSession, Throwable exception) {
        log.error("[practice {}] 传输异常", clientSession.getId(), exception);
        afterConnectionClosed(clientSession, CloseStatus.SERVER_ERROR);
    }

    // ── ASR 结果回调 ────────────────────────────────────────

    private void handleAsrResult(WebSocketSession clientSession, AsrResult result) {
        if (!clientSession.isOpen()) return;
        PracticeSession ps = registry.get(clientSession.getId());
        if (ps == null) return;

        String segmentId = ps.getAsr().getSegmentId();
        String text      = result.getText();

        if (!result.isFinal()) {
            sendMessage(clientSession, ServerMessage.asrPartial(segmentId, "en", text));
            return;
        }
        sendMessage(clientSession, ServerMessage.asrFinal(segmentId, "en", text));
        ps.setLatestUserText(text);
        runChat(clientSession, ps, segmentId, text);
    }

    // ── LLM 调用三种入口 ────────────────────────────────────

    private void runChat(WebSocketSession clientSession, PracticeSession ps,
                         String segmentId, String userText) {
        ps.recordUser(userText);
        List<ChatTurn> input = ps.buildLlmInput(null);
        chatLlmService.chatAsync(input)
                .thenAccept(fb -> {
                    ps.recordAssistant(fb.getReply());
                    sendMessage(clientSession,
                            ServerMessage.aiReply(segmentId,
                                    fb.getReply(), fb.getCorrection(), fb.getNote()));
                })
                .exceptionally(ex -> {
                    log.error("[practice {}] LLM 失败 seg={}",
                            clientSession.getId(), segmentId, ex);
                    sendMessage(clientSession,
                            ServerMessage.error("AI 回复失败: " + rootMessage(ex)));
                    return null;
                });
    }

    private void runKickoff(WebSocketSession clientSession, PracticeSession ps) {
        String kickoff = PracticePromptBuilder.buildKickoff(ps.getMode(), ps.getTopic());
        List<ChatTurn> input = ps.buildLlmInput(kickoff);
        String segmentId = ps.getAsr().getSegmentId();
        chatLlmService.chatAsync(input)
                .thenAccept(fb -> {
                    ps.recordAssistant(fb.getReply());
                    sendMessage(clientSession,
                            ServerMessage.aiReply(segmentId, fb.getReply(), "", ""));
                })
                .exceptionally(ex -> {
                    log.error("[practice {}] LLM kickoff 失败",
                            clientSession.getId(), ex);
                    sendMessage(clientSession,
                            ServerMessage.error("开场失败: " + rootMessage(ex)));
                    return null;
                });
    }

    private void runHint(WebSocketSession clientSession, PracticeSession ps) {
        List<ChatTurn> input = ps.buildLlmInput(PracticePromptBuilder.buildHintPrompt());
        chatLlmService.chatAsync(input)
                .thenAccept(fb -> sendMessage(clientSession, ServerMessage.hint(fb.getNote())))
                .exceptionally(ex -> {
                    log.error("[practice {}] LLM hint 失败",
                            clientSession.getId(), ex);
                    sendMessage(clientSession,
                            ServerMessage.error("提示生成失败: " + rootMessage(ex)));
                    return null;
                });
    }

    // ── 工具方法 ────────────────────────────────────────────

    private static String asString(Object v, String def) {
        return v == null ? def : v.toString();
    }

    private static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
        return cur.getMessage();
    }

    private void sendMessage(WebSocketSession session, ServerMessage msg) {
        if (!session.isOpen()) return;
        try {
            String json = MAPPER.writeValueAsString(msg);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException e) {
            log.error("[practice {}] 发送失败", session.getId(), e);
        }
    }
}
