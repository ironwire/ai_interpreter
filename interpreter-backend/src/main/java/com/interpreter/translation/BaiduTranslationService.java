package com.interpreter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * 百度「大模型文本翻译」API（双向）
 *
 * 端点：POST https://fanyi-api.baidu.com/ait/api/aiTextTranslate
 * 鉴权：Header Authorization: Bearer {API_KEY}
 * 请求体（JSON）：{"appid":..., "from":..., "to":..., "q":...}
 *
 * 配置 application.yml 中的 baidu.translate.secret-key 字段为该 API_KEY。
 *
 * @Async 注解：翻译在独立线程池执行，不阻塞 WebSocket IO 线程。
 * 需要在启动类加 @EnableAsync。
 */
@Slf4j
@Service
public class BaiduTranslationService {

    @Value("${baidu.translate.app-id}")
    private String appId;

    @Value("${baidu.translate.secret-key}")
    private String secretKey;

    @Value("${baidu.translate.url}")
    private String apiUrl;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 异步翻译。sourceLang="zh" → 中译英；"en" → 英译中
     */
    @Async
    public CompletableFuture<String> translateAsync(String text, String sourceLang) {
        String from = sourceLang;
        String to   = "zh".equals(sourceLang) ? "en" : "zh";
        try {
            return CompletableFuture.completedFuture(
                    callApi(text, from, to, appId, secretKey, apiUrl));
        } catch (Exception e) {
            log.error("百度翻译失败 [{}→{}] 原文: {}", from, to, text, e);
            return CompletableFuture.failedFuture(e);
        }
    }

    // ── 核心翻译逻辑（static，便于独立测试不依赖 Spring）─────

    /**
     * 直接调用百度大模型翻译 API。同步，抛出异常。
     *
     * apiKey 用作 Bearer Token，appId 放在请求体里。
     */
    public static String callApi(String text, String from, String to,
                                 String appId, String apiKey, String apiUrl)
            throws Exception {
        ObjectNode body = MAPPER.createObjectNode();
        body.put("appid", appId);
        body.put("from",  from);
        body.put("to",    to);
        body.put("q",     text);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type",  "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();

        HttpResponse<String> response = HTTP_CLIENT.send(
                request, HttpResponse.BodyHandlers.ofString());

        return parseTranslation(response.body());
    }

    /**
     * 解析响应。大模型翻译返回格式以官方为准，目前尝试以下几种常见结构：
     *   {"trans_result":[{"dst":"..."}]}        ← 沿用通用版结构
     *   {"data":{"trans_result":[{"dst":"..."}]}}
     *   {"data":{"dst":"..."}}  / {"result":{"dst":"..."}}
     * 解析失败会把原始响应放进异常信息，方便定位真实格式。
     */
    private static String parseTranslation(String responseBody) throws Exception {
        JsonNode root = MAPPER.readTree(responseBody);

        // 通用错误码字段（不同接口可能用 error_code / errno / code）
        if (root.has("error_code") || root.has("errno")
                || (root.has("code") && root.path("code").asInt(0) != 0)) {
            throw new RuntimeException("百度翻译 API 错误: " + responseBody);
        }

        String dst = findDst(root);
        if (dst != null && !dst.isEmpty()) return dst;

        throw new RuntimeException("百度翻译响应无法解析，原始内容: " + responseBody);
    }

    /** 在常见的几个层级里查找 trans_result[0].dst 或 dst 字段 */
    private static String findDst(JsonNode node) {
        if (node == null || node.isMissingNode()) return null;

        JsonNode tr = node.path("trans_result");
        if (tr.isArray() && !tr.isEmpty()) {
            String s = tr.get(0).path("dst").asText(null);
            if (s != null) return s;
        }
        if (node.has("dst")) return node.path("dst").asText(null);

        // 递归到 data / result 子节点
        String s = findDst(node.path("data"));
        if (s != null) return s;
        return findDst(node.path("result"));
    }
}
