package com.interpreter.asr;

import okhttp3.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * ═══════════════════════════════════════════════════════════
 *  MVP Step 1：独立验证讯飞 ASR WebSocket 连接
 * ═══════════════════════════════════════════════════════════
 *
 * 不依赖 Spring，直接 main() 运行，用于快速验证：
 *   1. 签名算法是否正确（能不能建立连接）
 *   2. 能不能收到讯飞的识别结果
 *
 * 测试方法：
 *   a) 填入真实的 APP_ID / API_KEY / API_SECRET
 *   b) 准备一个 16kHz / 16bit / 单声道 PCM 文件（约 3~5 秒）
 *      转换命令（需要 ffmpeg）：
 *        ffmpeg -i input.mp3 -ar 16000 -ac 1 -f s16le output.pcm
 *   c) 运行 main()，控制台应打印识别文本
 *
 * 如果看到 "code=0" 且有文字输出，签名通过 ✅
 * 如果看到 "10005 / 10006"，检查 APP_ID / KEY / SECRET ❌
 * 如果看到 "10013"，签名算法有误 ❌
 */
public class IflytekStandaloneTest {

    // ⚠️ 填入你的真实凭证（仅用于本地测试，不要提交到 Git）
    private static final String APP_ID     = "78c22f46";
    private static final String API_KEY    = "3c427f2e1043f0c8d78e3ff66ec8f033";
    private static final String API_SECRET = "ZmI3NzA3MGQ1MTI3NzhjOWIxM2I0NmU5";

    // 准备一段 PCM 测试音频的路径
    // 没有 PCM 文件时，代码会生成静音帧（仍可验证连接和签名）
    private static final String PCM_FILE_PATH = "test_zh.pcm"; //test.pcm

    // 识别语言："zh" 中文（含中英混读） / "en" 美式英语
    private static final String LANGUAGE = "zh";

    public static void main(String[] args) throws Exception {
        System.out.println("=== 讯飞 ASR WebSocket 独立测试 ===\n");

        // Step 1: 验证签名 URL 构造
        System.out.println("[Step 1] 构造鉴权 URL...");
        String authUrl = IflytekAuthUtils.buildAuthUrl(API_KEY, API_SECRET);
        System.out.println("鉴权 URL（前80字符）: " + authUrl.substring(0, 80) + "...\n");

        // Step 2: 连接 WebSocket 并发送音频
        CountDownLatch latch = new CountDownLatch(1);
        StringBuilder transcript = new StringBuilder();

        OkHttpClient client = new OkHttpClient.Builder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();

        Request request = new Request.Builder().url(authUrl).build();

        System.out.println("[Step 2] 连接讯飞 WebSocket...");
        client.newWebSocket(request, new WebSocketListener() {

            @Override
            public void onOpen(WebSocket ws, Response response) {
                System.out.println("✅ 连接成功！开始发送音频帧...\n");
                // 在新线程里发送，避免阻塞回调线程
                new Thread(() -> sendAudioFrames(ws, APP_ID)).start();
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                System.out.println("[收到响应] " + text);

                // 简单解析，完整解析见 IflytekAsrSession
                if (text.contains("\"code\":0")) {
                    if (text.contains("\"status\":2")) {
                        System.out.println("\n✅ 识别完成（status=2，最终结果）");
                        latch.countDown();
                    }
                } else {
                    System.out.println("❌ 收到错误响应，检查凭证配置");
                    latch.countDown();
                }
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                System.out.println("❌ WebSocket 连接失败: " + t.getMessage());
                if (response != null) {
                    System.out.println("   HTTP 状态码: " + response.code());
                    // 讯飞鉴权失败时会在 body 里返回明确原因
                    // 如 {"message":"HMAC signature does not match"} / "appid is invalid" / "no permission"
                    try (ResponseBody body = response.body()) {
                        if (body != null) {
                            System.out.println("   响应内容: " + body.string());
                        }
                    } catch (Exception ex) {
                        System.out.println("   读取响应体失败: " + ex.getMessage());
                    }
                }
                latch.countDown();
            }
        });

        // 等待最多 30 秒
        boolean done = latch.await(30, TimeUnit.SECONDS);
        if (!done) System.out.println("⏰ 超时，未收到最终结果");

        client.dispatcher().executorService().shutdown();
        System.out.println("\n=== 测试结束 ===");
    }

    /**
     * 模拟实时发送音频帧
     *
     * 每帧 1280 bytes = 16000Hz × 2bytes × 0.04s（40ms）
     * 优先读取 PCM_FILE_PATH 真实音频；找不到则回退到 2 秒静音
     */
    private static void sendAudioFrames(WebSocket ws, String appId) {
        try {
            byte[] allPcm = loadPcmOrSilence();
            int frameSize = 1280;
            int totalFrames = (allPcm.length + frameSize - 1) / frameSize;
            System.out.printf("[准备] 总字节数=%d，约 %.2f 秒，切成 %d 帧%n",
                    allPcm.length, allPcm.length / 32000.0, totalFrames);

            // 切帧
            for (int i = 0; i < totalFrames; i++) {
                int offset = i * frameSize;
                int len = Math.min(frameSize, allPcm.length - offset);
                byte[] frame = new byte[frameSize]; // 不足 1280 的末帧自动补 0
                System.arraycopy(allPcm, offset, frame, 0, len);

                if (i == 0) {
                    ws.send(IflytekFrameBuilder.buildFirstFrame(appId, LANGUAGE, frame));
                    System.out.println("[发送] 第一帧 [lang=" + LANGUAGE + "]");
                } else {
                    Thread.sleep(40); // 模拟实时采集间隔
                    ws.send(IflytekFrameBuilder.buildContinueFrame(frame));
                    if (i % 25 == 0) System.out.println("[发送] 第 " + (i + 1) + " 帧");
                }
            }

            // 发结束帧
            Thread.sleep(40);
            ws.send(IflytekFrameBuilder.buildLastFrame());
            System.out.println("[发送] 结束帧\n");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 读取 test.pcm；不存在则返回 2 秒静音用于纯连接验证
     */
    private static byte[] loadPcmOrSilence() {
        try {
            Path p = Path.of(PCM_FILE_PATH);
            if (Files.exists(p)) {
                byte[] data = Files.readAllBytes(p);
                System.out.println("[音频] 已加载 " + PCM_FILE_PATH);
                return data;
            }
        } catch (Exception e) {
            System.out.println("[音频] 读取 " + PCM_FILE_PATH + " 失败: " + e.getMessage());
        }
        System.out.println("[音频] 未找到 " + PCM_FILE_PATH + "，回退到 2 秒静音");
        return new byte[1280 * 50]; // 50 帧 × 1280 字节 = 2 秒静音
    }
}
