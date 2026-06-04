package com.interpreter.websocket.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 服务端 → 客户端的 WebSocket 消息
 *
 * type 取值（传译）:
 *   asr_partial - 实时中间转写结果（字幕跳动效果，可被覆盖）
 *   asr_final   - 最终转写结果（一段话说完，可入历史）
 *   translation - 翻译结果（通过 segmentId 与 asr_final 关联）
 *
 * type 取值（陪练，复用 asr_partial / asr_final 表示用户语音转写）:
 *   ai_reply    - AI 伙伴的下一句台词 + 对用户上句的改写 + 中文小贴士
 *   hint        - 学习者求助时的中文提示（不进入对话历史）
 *
 * 通用:
 *   error       - 错误通知
 *
 * 所有非空字段才序列化，前端按需取字段即可。
 */
@Data
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ServerMessage {

    private String type;

    /** 段落标识，asr_partial / asr_final / translation / ai_reply 同段共用同一个 ID */
    private String segmentId;

    // ── ASR 相关字段（asr_partial / asr_final）────────────
    /** 该段语言："zh" 或 "en" */
    private String lang;
    /** 转写文本 */
    private String text;

    // ── 翻译相关字段（translation）─────────────────────────
    private String srcLang;
    private String dstLang;
    private String src;
    private String dst;

    // ── 陪练 ai_reply 字段 ────────────────────────────────
    /** AI 下一句英文台词（会被 TTS 朗读） */
    private String reply;
    /** 对用户上一句的更地道改写 */
    private String correction;
    /** 一句中文小贴士 */
    private String note;

    // ── 错误（error）──────────────────────────────────────
    private String error;

    // ── 静态工厂方法 ───────────────────────────────────────

    public static ServerMessage asrPartial(String segmentId, String lang, String text) {
        ServerMessage m = new ServerMessage();
        m.type      = "asr_partial";
        m.segmentId = segmentId;
        m.lang      = lang;
        m.text      = text;
        return m;
    }

    public static ServerMessage asrFinal(String segmentId, String lang, String text) {
        ServerMessage m = new ServerMessage();
        m.type      = "asr_final";
        m.segmentId = segmentId;
        m.lang      = lang;
        m.text      = text;
        return m;
    }

    public static ServerMessage translation(String segmentId, String srcLang, String dstLang,
                                             String src, String dst) {
        ServerMessage m = new ServerMessage();
        m.type      = "translation";
        m.segmentId = segmentId;
        m.srcLang   = srcLang;
        m.dstLang   = dstLang;
        m.src       = src;
        m.dst       = dst;
        return m;
    }

    public static ServerMessage aiReply(String segmentId, String reply,
                                        String correction, String note) {
        ServerMessage m = new ServerMessage();
        m.type       = "ai_reply";
        m.segmentId  = segmentId;
        m.reply      = reply;
        m.correction = correction;
        m.note       = note;
        return m;
    }

    public static ServerMessage hint(String note) {
        ServerMessage m = new ServerMessage();
        m.type = "hint";
        m.note = note;
        return m;
    }

    public static ServerMessage error(String error) {
        ServerMessage m = new ServerMessage();
        m.type  = "error";
        m.error = error;
        return m;
    }
}
