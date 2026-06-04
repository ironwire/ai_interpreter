package com.interpreter.practice;

import com.interpreter.asr.IflytekAsrSession;
import com.interpreter.llm.ChatTurn;
import com.interpreter.llm.PracticePromptBuilder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 单个陪练 WebSocket 连接的运行时状态
 *
 * 持有：
 *   - 该会话的 persona / level / topic / mode（拼 prompt 用）
 *   - 复用的 IflytekAsrSession（语言固定 "en"）
 *   - 滑动窗口的对话历史（喂给 LLM）
 *
 * 线程安全：dialogue 与 latestUserText 都用 synchronized 保护，
 * 因为 ASR 回调线程和 LLM 回调线程可能并发访问。
 */
@Getter
public class PracticeSession {

    private final IflytekAsrSession asr;
    private final int historyTurns;

    private volatile String personaId = "alex";
    private volatile String level     = "intermediate";
    private volatile String mode      = "free";
    private volatile String topic     = "";

    /** user / assistant 对话历史（不含 system） */
    private final List<ChatTurn> dialogue = new ArrayList<>();

    /** 当前段刚刚定稿的用户原话（asr_final 推送后赋值） */
    private volatile String latestUserText = "";

    public PracticeSession(IflytekAsrSession asr, int historyTurns) {
        this.asr = asr;
        this.historyTurns = Math.max(1, historyTurns);
    }

    // ── 配置 ─────────────────────────────────────────────────

    public synchronized void configure(String personaId, String level,
                                       String mode, String topic) {
        if (personaId != null) this.personaId = personaId;
        if (level != null)     this.level     = level;
        if (mode != null)      this.mode      = mode;
        if (topic != null)     this.topic     = topic;
        dialogue.clear();
        latestUserText = "";
    }

    // ── ASR 段相关 ───────────────────────────────────────────

    public void setLatestUserText(String text) {
        this.latestUserText = text == null ? "" : text;
    }

    // ── 对话历史维护 ─────────────────────────────────────────

    public synchronized void recordUser(String text) {
        if (text == null || text.isBlank()) return;
        dialogue.add(ChatTurn.user(text));
        trim();
    }

    public synchronized void recordAssistant(String reply) {
        if (reply == null || reply.isBlank()) return;
        dialogue.add(ChatTurn.assistant(reply));
        trim();
    }

    /** 切换话题/重新开场时清空对话历史 */
    public synchronized void resetDialogue() {
        dialogue.clear();
        latestUserText = "";
    }

    /**
     * 组装本次喂给 LLM 的完整消息列表：
     *   [system, ...(最近 historyTurns*2 条), 可选 extraUser]
     *
     * extraUser 用于 kickoff / hint 这类不来自用户语音的虚构 user 消息。
     */
    public synchronized List<ChatTurn> buildLlmInput(String extraUser) {
        List<ChatTurn> out = new ArrayList<>();
        out.add(ChatTurn.system(
                PracticePromptBuilder.buildSystem(personaId, level, mode, topic)));
        out.addAll(dialogue);
        if (extraUser != null && !extraUser.isBlank()) {
            out.add(ChatTurn.user(extraUser));
        }
        return Collections.unmodifiableList(out);
    }

    // 滑动窗口：超过 historyTurns 轮（即 2*historyTurns 条）丢弃最早的
    private void trim() {
        int cap = historyTurns * 2;
        while (dialogue.size() > cap) {
            dialogue.remove(0);
        }
    }
}
