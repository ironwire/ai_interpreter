package com.interpreter.asr;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 讯飞 ASR 识别结果
 *
 * isFinal = false → 中间结果，字还在变
 * isFinal = true  → 最终结果，这句话说完了
 */
@Data
@AllArgsConstructor
public class AsrResult {
    private String text;
    private boolean isFinal;
}
