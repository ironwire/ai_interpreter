package com.interpreter.translation;

/**
 * ═══════════════════════════════════════════════════════════
 *  MVP Step 2：独立验证百度「大模型文本翻译」API 双向翻译
 * ═══════════════════════════════════════════════════════════
 *
 * 不依赖 Spring，直接 main() 运行，验证：
 *   1. Bearer Token + JSON body 调用方式是否正确
 *   2. 中→英、英→中 两个方向都能跑通
 *
 * 端点：POST https://fanyi-api.baidu.com/ait/api/aiTextTranslate
 * 鉴权：Authorization: Bearer {API_KEY}
 * 请求体：{"appid":"...","from":"zh","to":"en","q":"..."}
 */
public class BaiduTranslationStandaloneTest {

    // ⚠️ 填入你的真实凭证（不要提交到 Git）
    private static final String APP_ID  = "20260603002625053";
    private static final String API_KEY = "RYVk_d8fpc62kri7ct458c7s0"; // 作为 Bearer Token
    private static final String API_URL =
            "https://fanyi-api.baidu.com/ait/api/aiTextTranslate";

    public static void main(String[] args) throws Exception {
        System.out.println("=== 百度大模型翻译独立测试 ===\n");

        translateAndPrint("zh", "en", "今天天气真好，我们一起去公园散步吧。");
        translateAndPrint("en", "zh", "Hello, welcome to the world of interpretation.");
        translateAndPrint("zh", "en", "请问，最近的地铁站在哪里？");
        translateAndPrint("en", "zh", "How long will the meeting last?");

        System.out.println("=== 测试结束 ===");
    }

    private static void translateAndPrint(String from, String to, String text) {
        System.out.printf("[%s → %s]%n  原文: %s%n", from, to, text);
        try {
            String translated = BaiduTranslationService.callApi(
                    text, from, to, APP_ID, API_KEY, API_URL);
            System.out.printf("  译文: %s%n%n", translated);
        } catch (Exception e) {
            System.out.println("  ❌ 失败: " + e.getMessage() + "\n");
        }
    }
}
