// AudioWorklet 处理器：把 AudioContext 输入的 Float32 单声道音频转成
// 16-bit 小端 PCM，并按 640 samples（= 1280 字节 = 40ms @16kHz）一帧
// 通过 port.postMessage 发回主线程。
//
// 前端创建 AudioContext 时显式指定 sampleRate: 16000，浏览器会自动把
// MediaStream 重采样到 16kHz，因此这里无需自己做 resample。

class PCMProcessor extends AudioWorkletProcessor {
  constructor() {
    super()
    // 1280 字节 / 2 = 640 个 Int16 样本，刚好 40ms @16kHz
    this.FRAME_SAMPLES = 640
    this.buffer = new Int16Array(this.FRAME_SAMPLES)
    this.offset = 0
  }

  process(inputs) {
    const input = inputs[0]
    if (!input || input.length === 0) return true
    const channel = input[0]
    if (!channel) return true

    for (let i = 0; i < channel.length; i++) {
      let s = channel[i]
      if (s > 1) s = 1
      else if (s < -1) s = -1
      // Float32 [-1, 1] → Int16 [-32768, 32767]
      this.buffer[this.offset++] = s < 0 ? s * 0x8000 : s * 0x7fff
      if (this.offset >= this.FRAME_SAMPLES) {
        // 复制一份并 transfer，避免与下一帧共享底层 buffer
        const out = new Int16Array(this.buffer)
        this.port.postMessage(out.buffer, [out.buffer])
        this.offset = 0
      }
    }
    return true
  }
}

registerProcessor('pcm-processor', PCMProcessor)
