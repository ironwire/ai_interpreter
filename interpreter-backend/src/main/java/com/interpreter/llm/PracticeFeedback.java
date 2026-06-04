package com.interpreter.llm;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 陪练 LLM 一次回答的结构化输出
 *
 * reply       AI 伙伴的下一句英文台词（会被 TTS 朗读 + 字幕显示）
 * correction  对用户上一句的更地道改写（如果原句已经地道，可与原文一致）
 * note        一句中文小贴士，解释 correction 改在哪里、为什么
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PracticeFeedback {
    private String reply;
    private String correction;
    private String note;
}
