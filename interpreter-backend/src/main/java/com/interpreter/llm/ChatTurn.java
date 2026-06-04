package com.interpreter.llm;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 单条对话消息（喂给 LLM 时的最小单元）
 * role 取值："system" / "user" / "assistant"
 */
@Data
@AllArgsConstructor
public class ChatTurn {
    private String role;
    private String content;

    public static ChatTurn system(String content)    { return new ChatTurn("system", content); }
    public static ChatTurn user(String content)      { return new ChatTurn("user", content); }
    public static ChatTurn assistant(String content) { return new ChatTurn("assistant", content); }
}
