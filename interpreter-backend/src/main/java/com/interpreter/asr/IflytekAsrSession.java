package com.interpreter.asr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;

import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 讯飞实时 ASR WebSocket 会话
 *
 * 每个客户端连接对应一个 IflytekAsrSession 实例。
 * 通过 Consumer<AsrResult> 回调将识别结果传递给 InterpreterWsHandler。
 *
 * 线程安全说明：
 *   sendAudio()  由 Spring WebSocket 的 IO 线程调用
 *   onMessage()  由 OkHttp 的回调线程调用
 *   两者不共享状态，isFirstFrame 用 volatile 保证可见性
 */
@Slf4j
public class IflytekAsrSession {

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket 不设读超时
            .build();

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String appId;
    private final String apiKey;
    private final String apiSecret;
    private final Consumer<AsrResult> onResult;  // 回调给 Handler

    private WebSocket wsClient;
    private volatile boolean isFirstFrame = true;
    private volatile boolean isClosed = false;
    // status=2 之后置 true，直到下次 reset()。用于：
    //   - sendAudio() 静默忽略晚到的音频帧（避免触发讯飞 10165）
    //   - onFailure 把"已收尾后才出现"的写入失败降级为 debug（broken pipe 噪音）
    private volatile boolean utteranceClosed = false;
    // 当前识别语言："zh" 或 "en"，由 setLanguage() 设置，下次第一帧生效
    private volatile String language = "zh";
    // 当前段落 ID：每次 reset() 换新，供下游 partial/final/translation 串联
    private volatile String segmentId = newSegmentId();
    // 按句子序号(sn)索引识别结果。讯飞 pgs="apd" 表示追加新句、
    // pgs="rpl" + rg=[x,y] 表示用本帧内容替换 sn 在 [x,y] 范围内的旧句子。
    // 全文 = 按 sn 升序拼接所有 value。
    private final TreeMap<Integer, String> sentences = new TreeMap<>();

    public IflytekAsrSession(String appId, String apiKey, String apiSecret,
                              Consumer<AsrResult> onResult) {
        this.appId     = appId;
        this.apiKey    = apiKey;
        this.apiSecret = apiSecret;
        this.onResult  = onResult;
        connect();
    }

    // ── 连接讯飞 WebSocket ──────────────────────────────────

    private void connect() {
        try {
            String authUrl = IflytekAuthUtils.buildAuthUrl(apiKey, apiSecret);
            Request request = new Request.Builder().url(authUrl).build();
            wsClient = HTTP_CLIENT.newWebSocket(request, new IflytekListener());
            log.debug("讯飞 ASR WebSocket 已发起连接");
        } catch (Exception e) {
            log.error("讯飞 ASR 连接失败", e);
        }
    }

    // ── 对外接口 ────────────────────────────────────────────

    /**
     * 发送音频帧（由 InterpreterWsHandler 持续调用）
     * 第一帧自动携带业务参数，后续帧只携带音频数据
     */
    public void sendAudio(byte[] pcmData) {
        if (isClosed || utteranceClosed || wsClient == null) return;
        String frame;
        if (isFirstFrame) {
            frame = IflytekFrameBuilder.buildFirstFrame(appId, language, pcmData);
            isFirstFrame = false;
            log.debug("发送第一帧 [lang={}]，音频字节数: {}", language, pcmData.length);
        } else {
            frame = IflytekFrameBuilder.buildContinueFrame(pcmData);
        }
        wsClient.send(frame);
    }

    /**
     * 设置下一段识别使用的语言（"zh" 或 "en"）
     * 仅修改字段，需在 reset() 重连后才会作用于新连接的第一帧
     */
    public void setLanguage(String lang) {
        if (lang == null) return;
        this.language = lang;
        log.debug("ASR 语言切换为: {}", lang);
    }

    public String getLanguage() {
        return language;
    }

    public String getSegmentId() {
        return segmentId;
    }

    /**
     * 通知讯飞本段音频结束
     * 说话者停顿后，由客户端发 {"action":"end"} 触发
     */
    public void endUtterance() {
        if (isClosed || utteranceClosed || wsClient == null) return;
        wsClient.send(IflytekFrameBuilder.buildLastFrame());
        log.debug("发送结束帧");
    }

    /**
     * 重置为初始状态，准备下一段音频
     *
     * 讯飞 IAT 在返回 status=2 后会主动关闭连接，且每个连接只识别一段（一帧 first +
     * 多帧 continue + 一帧 last）。所以每段新音频开始前必须重新建立 WebSocket。
     */
    public void reset() {
        if (wsClient != null) {
            wsClient.close(1000, "reset for next utterance");
        }
        isFirstFrame    = true;
        utteranceClosed = false;
        segmentId       = newSegmentId();
        synchronized (sentences) { sentences.clear(); }
        connect();
        log.debug("ASR Session 已重置并重连 [lang={}, segmentId={}]", language, segmentId);
    }

    private static String newSegmentId() {
        return "seg-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** 关闭 WebSocket 连接（客户端断开时调用） */
    public void close() {
        isClosed = true;
        if (wsClient != null) {
            wsClient.close(1000, "client disconnected");
        }
    }

    // ── 讯飞响应监听器 ──────────────────────────────────────

    private class IflytekListener extends WebSocketListener {

        @Override
        public void onOpen(WebSocket ws, Response response) {
            log.info("讯飞 ASR WebSocket 连接成功");
        }

        @Override
        public void onMessage(WebSocket ws, String text) {
            try {
                JsonNode root = MAPPER.readTree(text);
                int code = root.path("code").asInt();

                if (code != 0) {
                    log.error("讯飞 ASR 返回错误: code={}, sid={}, message={}",
                            code,
                            root.path("sid").asText(),
                            root.path("message").asText());
                    return;
                }

                JsonNode data   = root.path("data");
                int      status = data.path("status").asInt();
                JsonNode result = data.path("result");
                int      sn     = result.path("sn").asInt();
                String   pgs    = result.path("pgs").asText("");
                String   chunk  = extractText(data);

                // 按 pgs 语义更新 sentences，然后拼出本段完整文本
                String fullText;
                synchronized (sentences) {
                    if ("rpl".equals(pgs)) {
                        JsonNode rg = result.path("rg");
                        if (rg.isArray() && rg.size() == 2) {
                            int from = rg.get(0).asInt();
                            int to   = rg.get(1).asInt();
                            for (int k = from; k <= to; k++) sentences.remove(k);
                        }
                    }
                    if (!chunk.isEmpty()) sentences.put(sn, chunk);
                    fullText = String.join("", sentences.values());
                }

                boolean isFinal = (status == 2);
                if (fullText.isEmpty()) {
                    if (isFinal) log.debug("ASR final 触发但累积为空，跳过");
                    return;
                }
                log.debug("ASR 结果 [isFinal={}, sn={}, pgs={}]: {}", isFinal, sn, pgs, fullText);
                onResult.accept(new AsrResult(fullText, isFinal));

                // 讯飞 IAT 在 status=2 后会等几秒再主动关链路；这期间如果我们继续
                // 持有 socket，要么收到一条 code=10165 "invalid handle"，要么 OkHttp
                // writer 触发 broken pipe。这里主动收尾，等下一段 reset() 再连。
                if (isFinal) {
                    utteranceClosed = true;
                    try {
                        ws.close(1000, "utterance complete");
                    } catch (Exception ignore) { /* noop */ }
                }

            } catch (Exception e) {
                log.error("解析讯飞响应异常，原始内容: {}", text, e);
            }
        }

        @Override
        public void onFailure(WebSocket ws, Throwable t, Response response) {
            // 客户端已主动 close 或 utterance 已收尾的失败是预期内的尾流，降级为 debug
            if (isClosed || utteranceClosed) {
                log.debug("讯飞 ASR 收尾阶段 socket 关闭：{}", t.toString());
                return;
            }
            log.error("讯飞 ASR WebSocket 异常断开", t);
            // TODO: 生产环境在此实现自动重连（带退避策略）
        }

        @Override
        public void onClosed(WebSocket ws, int code, String reason) {
            log.info("讯飞 ASR WebSocket 正常关闭: code={}, reason={}", code, reason);
        }

        /**
         * 提取识别文本
         *
         * 讯飞返回结构：
         *   data.result.ws[n].cw[0].w  → 第 n 个词的最优候选
         *
         * 关于 pgs 字段（开启 wpgs 后会出现）：
         *   pgs="apd" → 追加，本次结果拼在前面内容之后（正常情况）
         *   pgs="rpl" → 替换，用 rg 指定的范围替换之前的内容（纠错）
         *
         * 当前实现：直接拼接当前帧的词，忽略 pgs/rg。
         * 对于口译辅助场景，final 结果才会展示，影响不大。
         * 如需实现完整的流式纠错效果，可在 Handler 层维护 accumulator。
         */
        private String extractText(JsonNode data) {
            JsonNode ws = data.path("result").path("ws");
            if (ws.isMissingNode() || ws.isEmpty()) return "";

            StringBuilder sb = new StringBuilder();
            for (JsonNode wordNode : ws) {
                JsonNode cw = wordNode.path("cw");
                if (!cw.isEmpty()) {
                    sb.append(cw.get(0).path("w").asText());
                }
            }
            return sb.toString();
        }
    }
}
