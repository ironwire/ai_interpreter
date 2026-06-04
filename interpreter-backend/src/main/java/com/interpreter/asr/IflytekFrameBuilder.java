package com.interpreter.asr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Base64;

/**
 * 讯飞 ASR WebSocket 数据帧构造
 *
 * 帧状态：
 *   0 = FIRST    → 携带 common（appId）+ business（识别参数）+ data（第一段音频）
 *   1 = CONTINUE → 只有 data（持续发送音频）
 *   2 = LAST     → 只有 data（audio 为空），通知服务端本次识别结束
 *
 * 音频格式要求：PCM，16kHz，16-bit，单声道
 * 每帧大小建议：40ms 音频 = 16000 × 2 × 0.04 = 1280 bytes
 */
public class IflytekFrameBuilder {

    private static final int STATUS_FIRST    = 0;
    private static final int STATUS_CONTINUE = 1;
    private static final int STATUS_LAST     = 2;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 第一帧：包含完整业务参数
     *
     * lang        "zh" → 中文普通话（含中英混读），"en" → 美式英语
     * dwa="wpgs"  开启流式结果（强烈建议），否则要等整句说完才返回
     * vad_eos     静音检测超时（毫秒），口译场景建议 3000~5000
     * ptt=0       关闭标点预测（口译场景不需要）
     */
    public static String buildFirstFrame(String appId, String lang, byte[] audioPcm) {
        ObjectNode root = MAPPER.createObjectNode();

        ObjectNode common = root.putObject("common");
        common.put("app_id", appId);

        ObjectNode business = root.putObject("business");
        if ("en".equalsIgnoreCase(lang)) {
            business.put("language", "en_us");
        } else {
            business.put("language", "zh_cn");
            business.put("accent",   "mandarin");
        }
        business.put("domain",   "iat");
        business.put("vad_eos",  3000);
        business.put("dwa",      "wpgs");  // ⭐ 开启流式，必加
        business.put("ptt",      0);

        appendData(root, audioPcm, STATUS_FIRST);
        return root.toString();
    }

    /** 中间帧：持续发送音频 */
    public static String buildContinueFrame(byte[] audioPcm) {
        ObjectNode root = MAPPER.createObjectNode();
        appendData(root, audioPcm, STATUS_CONTINUE);
        return root.toString();
    }

    /** 结束帧：通知服务端音频流结束 */
    public static String buildLastFrame() {
        ObjectNode root = MAPPER.createObjectNode();
        appendData(root, new byte[0], STATUS_LAST);
        return root.toString();
    }

    private static void appendData(ObjectNode root, byte[] audioPcm, int status) {
        ObjectNode data = root.putObject("data");
        data.put("status",   status);
        data.put("format",   "audio/L16;rate=16000");
        data.put("encoding", "raw");
        data.put("audio",    Base64.getEncoder().encodeToString(audioPcm));
    }
}
