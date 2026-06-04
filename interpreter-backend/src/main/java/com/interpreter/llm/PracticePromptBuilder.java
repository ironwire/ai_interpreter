package com.interpreter.llm;

/**
 * 把 persona / level / topic / mode 拼成给 LLM 的 system prompt
 *
 * 输出契约：模型必须返回严格 JSON：
 *   {"reply": "...", "correction": "...", "note": "..."}
 * - reply       AI 用英文给出的下一句，1~2 句话，口语化
 * - correction  对 user 上一句更地道的英文改写；如果原文已经地道，原样返回
 * - note        一句中文点评（10~40 字），指出 correction 改了什么、为什么
 */
public class PracticePromptBuilder {

    public static String buildSystem(String personaId, String level, String mode, String topic) {
        String persona = personaProfile(personaId);
        String levelLine = levelGuidance(level);
        String modeLine = modeGuidance(mode, topic);

        return """
                You are %s — a friendly AI language partner helping a Chinese learner practice spoken English.

                ## Style
                - Speak naturally and warmly, like a real friend.
                - Keep each reply short: 1 to 2 sentences, no lectures.
                - End with a light, open question to keep the conversation going.
                - %s
                - %s

                ## What you must do every turn
                1. Read the learner's latest message (it comes from speech recognition and may have small errors).
                2. Continue the conversation with a natural English reply.
                3. Provide a more idiomatic rewrite of the learner's message in `correction`.
                   - If their message is already idiomatic, set `correction` equal to the original.
                4. Write a short Chinese note (10-40 Chinese characters) explaining the key change.
                   - If nothing needed fixing, set `note` to "表达自然，继续保持".

                ## Output format (STRICT)
                Respond with ONLY a JSON object — no markdown, no code fences, no extra commentary:
                {"reply":"...", "correction":"...", "note":"..."}
                """
                .formatted(persona, levelLine, modeLine);
    }

    /** 提示词：让 LLM 主动起话题 / 换话题（不参考用户输入） */
    public static String buildKickoff(String mode, String topic) {
        String hint = modeGuidance(mode, topic);
        return "Greet the learner warmly in 1 sentence and open the conversation with one engaging question. "
                + hint
                + " Output the same JSON shape; for the first turn set `correction` to \"\" and `note` to \"\".";
    }

    /** 让 LLM 给一句中文提示，帮助卡壳的学习者继续表达 */
    public static String buildHintPrompt() {
        return "学习者卡住了，需要中文提示。基于上下文，给一句 15-30 字的中文小提示，"
                + "鼓励他用一个具体的英文表达继续说下去。"
                + "只返回 JSON：{\"reply\":\"\", \"correction\":\"\", \"note\":\"中文提示内容\"}";
    }

    // ── 子模块 ───────────────────────────────────────────────

    private static String personaProfile(String personaId) {
        if ("mia".equalsIgnoreCase(personaId)) {
            return "Mia, an upbeat and chatty companion who loves to share fun stories";
        }
        // 默认 alex
        return "Alex, a kind and patient companion who encourages the learner";
    }

    private static String levelGuidance(String level) {
        return switch (level == null ? "" : level.toLowerCase()) {
            case "beginner"    -> "Use simple A2-level vocabulary and short sentences; avoid idioms.";
            case "advanced"    -> "Use natural C1-level English including common idioms and phrasal verbs.";
            default            -> "Use natural B1-B2 English; occasional common idioms are welcome.";
        };
    }

    private static String modeGuidance(String mode, String topic) {
        if ("topic".equalsIgnoreCase(mode) && topic != null && !topic.isBlank()) {
            return "Stay on the topic: \"" + topic + "\".";
        }
        if ("pron".equalsIgnoreCase(mode)) {
            return "Encourage clear pronunciation; pick replies that use easy-to-pronounce words.";
        }
        return "Free chat about everyday life.";
    }
}
