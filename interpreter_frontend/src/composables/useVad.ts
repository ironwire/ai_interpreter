// Browser VAD —— 极简版（RMS 阈值 + hangover）
//
// 设计原则：
//   - 不创建 AudioContext / MediaStream，由调用方（usePractice）持有并传入；
//     这样可以和已有的麦克风采集链复用同一个 source node，不重复 getUserMedia。
//   - 只负责"判断当前是否在说话"，由 onVoiceStart/onVoiceEnd 通知，外部去推 PCM
//     / 改状态。
//   - pause() 用于 AI 朗读时禁用，避免扬声器回声把 TTS 自己的声音判成用户开口。
//
// 调参指南：把所有可调参数集中在 createVad 的 options 里，便于 D6 再统一抽常量。

export interface VadOptions {
  /** RMS（0~1）超过这个值且持续 voiceFrameMs 视为开始说话 */
  startThreshold?: number
  /** RMS 低于这个值且持续 silenceHangoverMs 视为说完 */
  endThreshold?: number
  /** 起音判定需要持续多久 */
  voiceFrameMs?: number
  /** 静音 hangover：低于阈值持续多久才算结束 */
  silenceHangoverMs?: number
  /** RMS 采样间隔 */
  pollIntervalMs?: number
}

export interface VadHandlers {
  onVoiceStart?: () => void
  onVoiceEnd?: () => void
}

export interface VadController {
  /** 接入 source（一般是 createMediaStreamSource(micStream)），开始监听 */
  attach(context: AudioContext, source: AudioNode): void
  /** 卸下监听并释放分析节点；可重复 attach */
  detach(): void
  /** 暂停判定（不改变 attach 状态）。speaking 期间用。 */
  pause(): void
  /** 恢复判定。如果暂停期间正在 speaking，会把内部状态当成"刚静音"重新冷启动 */
  resume(): void
  /** 当前是否处于"正在说话"判定 */
  isSpeaking(): boolean
  /** 释放一切 */
  teardown(): void
}

const DEFAULTS: Required<VadOptions> = {
  startThreshold: 0.02,
  endThreshold: 0.015,
  voiceFrameMs: 150,
  silenceHangoverMs: 800,
  pollIntervalMs: 50,
}

export function createVad(handlers: VadHandlers, options: VadOptions = {}): VadController {
  const opts: Required<VadOptions> = { ...DEFAULTS, ...options }

  let analyser: AnalyserNode | null = null
  let source: AudioNode | null = null
  let buffer: Float32Array | null = null
  let timer: ReturnType<typeof setInterval> | null = null

  let paused = false
  let speaking = false
  // 起音 / 停顿状态累计的"已持续毫秒"
  let voiceAccumMs = 0
  let silenceAccumMs = 0

  function computeRms(): number {
    if (!analyser || !buffer) return 0
    analyser.getFloatTimeDomainData(buffer)
    let sum = 0
    for (let i = 0; i < buffer.length; i++) {
      const v = buffer[i]
      sum += v * v
    }
    return Math.sqrt(sum / buffer.length)
  }

  function tick() {
    if (paused) return
    const rms = computeRms()
    if (!speaking) {
      if (rms >= opts.startThreshold) {
        voiceAccumMs += opts.pollIntervalMs
        if (voiceAccumMs >= opts.voiceFrameMs) {
          speaking = true
          voiceAccumMs = 0
          silenceAccumMs = 0
          handlers.onVoiceStart?.()
        }
      } else {
        voiceAccumMs = 0
      }
    } else {
      if (rms <= opts.endThreshold) {
        silenceAccumMs += opts.pollIntervalMs
        if (silenceAccumMs >= opts.silenceHangoverMs) {
          speaking = false
          silenceAccumMs = 0
          voiceAccumMs = 0
          handlers.onVoiceEnd?.()
        }
      } else {
        silenceAccumMs = 0
      }
    }
  }

  function attach(context: AudioContext, src: AudioNode) {
    detach()
    analyser = context.createAnalyser()
    analyser.fftSize = 1024
    analyser.smoothingTimeConstant = 0.2
    buffer = new Float32Array(analyser.fftSize)
    source = src
    source.connect(analyser)
    paused = false
    speaking = false
    voiceAccumMs = 0
    silenceAccumMs = 0
    timer = setInterval(tick, opts.pollIntervalMs)
  }

  function detach() {
    if (timer) { clearInterval(timer); timer = null }
    try { source?.disconnect(analyser as AudioNode) } catch { /* noop */ }
    analyser = null
    buffer = null
    source = null
    speaking = false
    voiceAccumMs = 0
    silenceAccumMs = 0
  }

  function pause() {
    paused = true
    // 暂停期间复位累计，恢复后从"安静"重新起步
    voiceAccumMs = 0
    silenceAccumMs = 0
  }

  function resume() {
    paused = false
    speaking = false
    voiceAccumMs = 0
    silenceAccumMs = 0
  }

  function teardown() {
    detach()
  }

  return { attach, detach, pause, resume, isSpeaking: () => speaking, teardown }
}
