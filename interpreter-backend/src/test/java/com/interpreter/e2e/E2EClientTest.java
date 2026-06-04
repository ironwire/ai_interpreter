package com.interpreter.e2e;

import okhttp3.*;
import okio.ByteString;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ═══════════════════════════════════════════════════════════
 *  MVP Step 3：端到端测试客户端
 * ═══════════════════════════════════════════════════════════
 *
 * 运行前提：Spring 应用已启动（mvn spring-boot:run）
 *
 * 流程：
 *   1. 连 ws://localhost:8080/ws/interpret
 *   2. 发 {"action":"start","lang":"en"}（test.pcm 是英文录音）
 *   3. 按 1280 字节切帧、每帧间隔 40ms 推送 test.pcm
 *   4. 发 {"action":"end"} 触发讯飞 final 结果
 *   5. 打印收到的所有下行消息（asr_partial / asr_final / translation）
 *   6. 收到 translation 后或超时后关闭连接
 *
 * 要测中文场景：把 LANG 改成 "zh"，PCM_FILE 换成中文录音。
 */
public class E2EClientTest {

    private static final String WS_URL    = "ws://localhost:8080/ws/interpret";
    private static final String PCM_FILE  = "test.pcm";
    private static final String LANG      = "en";       // "zh" or "en"，与 PCM 内容匹配
    private static final int    FRAME_LEN = 1280;        // 40ms @ 16kHz 16bit mono
    private static final long   TIMEOUT_S = 30;

    public static void main(String[] args) throws Exception {
        byte[] pcm = Files.readAllBytes(Path.of(PCM_FILE));
        int frames = (pcm.length + FRAME_LEN - 1) / FRAME_LEN;
        System.out.printf("[准备] %s 字节数=%d，切成 %d 帧（约 %.2f 秒）%n",
                PCM_FILE, pcm.length, frames, pcm.length / 32000.0);

        OkHttpClient client = new OkHttpClient.Builder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();

        CountDownLatch translationDone = new CountDownLatch(1);
        AtomicBoolean  gotTranslation  = new AtomicBoolean(false);

        Request request = new Request.Builder().url(WS_URL).build();
        WebSocket ws = client.newWebSocket(request, new WebSocketListener() {
            @Override public void onOpen(WebSocket ws, Response response) {
                System.out.println("[WS] 已连接 " + WS_URL);
            }
            @Override public void onMessage(WebSocket ws, String text) {
                System.out.println("[收] " + text);
                if (text.contains("\"type\":\"translation\"")) {
                    gotTranslation.set(true);
                    translationDone.countDown();
                } else if (text.contains("\"type\":\"error\"")) {
                    translationDone.countDown();
                }
            }
            @Override public void onClosing(WebSocket ws, int code, String reason) {
                System.out.printf("[WS] 关闭中: code=%d, reason=%s%n", code, reason);
            }
            @Override public void onFailure(WebSocket ws, Throwable t, Response response) {
                System.err.println("[WS] 异常: " + t.getMessage());
                translationDone.countDown();
            }
        });

        // 等待连接握手完成
        Thread.sleep(500);

        // 1) start 指令
        String startCmd = String.format("{\"action\":\"start\",\"lang\":\"%s\"}", LANG);
        ws.send(startCmd);
        System.out.println("[发] " + startCmd);
        Thread.sleep(200);  // 让后端走完讯飞重连，再开始送音频

        // 2) 推音频帧
        for (int i = 0; i < frames; i++) {
            int from = i * FRAME_LEN;
            int to   = Math.min(from + FRAME_LEN, pcm.length);
            byte[] chunk = new byte[FRAME_LEN];
            System.arraycopy(pcm, from, chunk, 0, to - from);  // 最后一帧不足补 0
            ws.send(ByteString.of(chunk));
            if (i % 25 == 0) System.out.printf("[发] 第 %d/%d 帧%n", i + 1, frames);
            Thread.sleep(40);
        }

        // 3) end 指令
        ws.send("{\"action\":\"end\"}");
        System.out.println("[发] {\"action\":\"end\"}");

        // 4) 等翻译回来（或超时）
        boolean done = translationDone.await(TIMEOUT_S, TimeUnit.SECONDS);
        if (!done) System.out.println("[超时] 未在 " + TIMEOUT_S + " 秒内收到 translation");
        else if (gotTranslation.get()) System.out.println("[完成] 已收到 translation ✅");

        Thread.sleep(500);  // 让收尾消息打印完
        ws.close(1000, "test done");
        client.dispatcher().executorService().shutdown();
        System.out.println("=== 端到端测试结束 ===");
    }
}
