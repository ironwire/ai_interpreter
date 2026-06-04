package com.interpreter.asr;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 讯飞 WebSocket API 鉴权 URL 构造
 *
 * 签名流程（按顺序，顺序错了必报 401）：
 *
 *  1. date   →  RFC1123 格式，GMT 时区，必须英文
 *  2. signatureOrigin  →  三行拼接，只用 \n
 *  3. signature  →  HMAC-SHA256(apiSecret, signatureOrigin) → Base64
 *  4. authorizationOrigin  →  固定格式字符串
 *  5. authorization  →  Base64(authorizationOrigin)  ← 整体再 Base64，容易漏掉
 *  6. 最终 URL  →  date 和 authorization 都要 URLEncode
 */
public class IflytekAuthUtils {

    private static final String HOST = "iat-api.xfyun.cn";
    private static final String PATH = "/v2/iat";

    public static String buildAuthUrl(String apiKey, String apiSecret)
            throws Exception {

        // Step 1: RFC1123 + GMT（讯飞服务器容忍约 ±5 分钟时差）
        SimpleDateFormat sdf = new SimpleDateFormat(
                "EEE, dd MMM yyyy HH:mm:ss z", Locale.ENGLISH);
        sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
        String date = sdf.format(new Date());

        // Step 2: 签名原串，严格三行，只用 \n
        String signatureOrigin = "host: " + HOST + "\n"
                + "date: " + date + "\n"
                + "GET " + PATH + " HTTP/1.1";

        // Step 3: HMAC-SHA256 → Base64
        String signature = hmacSha256Base64(apiSecret, signatureOrigin);

        // Step 4 & 5: authorization 原串 → 整体 Base64
        String authorizationOrigin = String.format(
                "api_key=\"%s\", algorithm=\"hmac-sha256\", " +
                "headers=\"host date request-line\", signature=\"%s\"",
                apiKey, signature);
        String authorization = Base64.getEncoder()
                .encodeToString(authorizationOrigin.getBytes(StandardCharsets.UTF_8));

        // Step 6: 拼接最终 URL（date 含空格和逗号，必须 URLEncode）
        return "wss://" + HOST + PATH + "?"
                + "host=" + URLEncoder.encode(HOST, StandardCharsets.UTF_8)
                + "&date=" + URLEncoder.encode(date, StandardCharsets.UTF_8)
                + "&authorization=" + URLEncoder.encode(authorization, StandardCharsets.UTF_8);
    }

    private static String hmacSha256Base64(String secret, String data)
            throws Exception {
        SecretKeySpec key = new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(key);
        byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(raw);
    }
}
