package com.interpreter.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.interpreter.config.DashScopeConfig;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * DashScope (通义千问) 的对话实现
 *
 * 走 OpenAI 兼容端点：POST {base-url}/chat/completions
 * 启用 response_format=json_object 让模型严格输出 JSON，
 * 我们再解析为 {@link PracticeFeedback}。
 *
 * @Async 在独立线程池跑，不阻塞 WebSocket IO 线程。需 @EnableAsync。
 */
@Slf4j
@Service
public class DashScopeChatService implements ChatLlmService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final MediaType JSON = MediaType.parse("application/json");

    @Autowired
    private DashScopeConfig config;

    private OkHttpClient client;

    private OkHttpClient http() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(config.getTimeoutSeconds(), TimeUnit.SECONDS)
                    .build();
        }
        return client;
    }

    @Override
    @Async
    public CompletableFuture<PracticeFeedback> chatAsync(List<ChatTurn> history) {
        try {
            return CompletableFuture.completedFuture(callOnce(history));
        } catch (Exception e) {
            log.error("DashScope 调用失败", e);
            return CompletableFuture.failedFuture(e);
        }
    }

    // ── 核心调用 ─────────────────────────────────────────────

    private PracticeFeedback callOnce(List<ChatTurn> history) throws IOException {
        if (config.getApiKey() == null || config.getApiKey().isBlank()) {
            throw new IllegalStateException(
                    "DASHSCOPE_API_KEY 未配置；请通过环境变量注入或在 application.yml 中设置 dashscope.api-key");
        }

        ObjectNode body = MAPPER.createObjectNode();
        body.put("model", config.getModel());
        body.put("temperature", 0.7);
        // 强制 JSON 输出，OpenAI 兼容字段
        ObjectNode rf = body.putObject("response_format");
        rf.put("type", "json_object");

        ArrayNode messages = body.putArray("messages");
        for (ChatTurn t : history) {
            ObjectNode m = messages.addObject();
            m.put("role", t.getRole());
            m.put("content", t.getContent());
        }

        Request request = new Request.Builder()
                .url(config.getBaseUrl() + "/chat/completions")
                .header("Authorization", "Bearer " + config.getApiKey())
                .header("Content-Type", "application/json")
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        try (Response resp = http().newCall(request).execute()) {
            String text = resp.body() != null ? resp.body().string() : "";
            if (!resp.isSuccessful()) {
                throw new IOException("DashScope HTTP " + resp.code() + ": " + text);
            }
            return parseFeedback(text);
        }
    }

    /**
     * 期望响应：
     *   { "choices":[ { "message":{ "content":"{\"reply\":\"...\",\"correction\":\"...\",\"note\":\"...\"}" } } ] }
     * 解析两层：先取 content 字符串，再把它当 JSON 解析。
     */
    private PracticeFeedback parseFeedback(String responseBody) throws IOException {
        JsonNode root = MAPPER.readTree(responseBody);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            throw new IOException("DashScope 响应缺少 choices: " + responseBody);
        }
        String content = choices.get(0).path("message").path("content").asText("");
        if (content.isBlank()) {
            throw new IOException("DashScope 响应 content 为空: " + responseBody);
        }
        // 模型有时会包 ```json ... ``` 即便开了 json mode，做一层兜底
        String cleaned = stripJsonFence(content.trim());
        JsonNode obj = MAPPER.readTree(cleaned);
        return new PracticeFeedback(
                obj.path("reply").asText(""),
                obj.path("correction").asText(""),
                obj.path("note").asText("")
        );
    }

    private static String stripJsonFence(String s) {
        if (s.startsWith("```")) {
            int firstNl = s.indexOf('\n');
            int lastFence = s.lastIndexOf("```");
            if (firstNl > 0 && lastFence > firstNl) {
                return s.substring(firstNl + 1, lastFence).trim();
            }
        }
        return s;
    }
}
