package com.interpreter.llm;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 对话式 LLM 抽象层
 *
 * 当前实现：DashScopeChatService（通义千问 OpenAI 兼容端点）
 * 未来若想换供应商（DeepSeek / GLM / 文心），只新增一个实现即可。
 */
public interface ChatLlmService {

    /**
     * 异步生成一轮陪练回复。
     *
     * @param history 含 system + 历史 user/assistant 轮次，按时间顺序排列
     * @return 结构化输出 {reply, correction, note}
     */
    CompletableFuture<PracticeFeedback> chatAsync(List<ChatTurn> history);
}
