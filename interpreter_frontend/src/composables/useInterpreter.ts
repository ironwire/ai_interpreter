import { computed, onUnmounted, ref } from "vue"

// Consecutive interpretation has distinct, turn-based phases:
//  idle       → waiting for the speaker
//  recording  → speaker is talking, ASR builds up the source segment (NO translation yet)
//  translating→ the whole captured segment is being interpreted
// After translating, the finished pair is archived and we return to idle for the next turn.
export type MicState = "idle" | "recording" | "translating"
export type Direction = "cn-en" | "en-cn"

export interface TranscriptEntry {
  id: number
  source: string
  target: string
  time: string
}

// Server → client messages from the Spring Boot backend.
interface ServerMessage {
  type: "asr_partial" | "asr_final" | "translation" | "error"
  segmentId?: string
  lang?: string
  text?: string
  srcLang?: string
  dstLang?: string
  src?: string
  dst?: string
  error?: string
}

// Resolve WebSocket endpoint. In dev the page is served by Vite and /ws is
// proxied to the backend (see vite.config.ts). Override with VITE_WS_URL.
function resolveWsUrl(): string {
  const override = (import.meta.env as { VITE_WS_URL?: string }).VITE_WS_URL
  if (override) return override
  const scheme = location.protocol === "https:" ? "wss" : "ws"
  return `${scheme}://${location.host}/ws/interpret`
}

export function useInterpreter() {
  const micState = ref<MicState>("idle")
  const direction = ref<Direction>("cn-en")
  const connected = ref(false)

  // Source text captured during the current recording turn (ASR).
  const liveSource = ref("")
  // Translation of the current segment, streamed during the translating phase.
  const liveTarget = ref("")
  // True only while the translation is being produced (drives the caret).
  const isTranslating = computed(() => micState.value === "translating")

  const history = ref<TranscriptEntry[]>([])

  const isRecording = computed(() => micState.value === "recording")
  const isBusy = computed(() => micState.value !== "idle")

  let entryId = 0

  // Long-lived resources, created lazily on first turn and reused across turns.
  let ws: WebSocket | null = null
  let wsReady: Promise<void> | null = null
  let audioContext: AudioContext | null = null
  let micStream: MediaStream | null = null
  let sourceNode: MediaStreamAudioSourceNode | null = null
  let workletNode: AudioWorkletNode | null = null
  let workletLoaded = false

  // Per-turn state.
  let streaming = false               // gate forwarding worklet PCM into ws
  let currentSegmentId: string | null = null
  let lastSourceText = ""
  // Typewriter timer that paints the translated text into liveTarget one char
  // at a time, simulating a streaming LLM response. Baidu 的大模型文本翻译
  // 端点目前一次性返回完整 dst，前端模拟流式即可。
  let typeTimer: ReturnType<typeof setInterval> | null = null
  const TYPE_INTERVAL_MS = 28

  function clearTypeTimer() {
    if (typeTimer) {
      clearInterval(typeTimer)
      typeTimer = null
    }
  }

  function streamTranslationOut(src: string, dst: string) {
    clearTypeTimer()
    liveTarget.value = ""
    if (!dst) {
      finalizeTurn(src, dst)
      return
    }
    const chars = [...dst]
    let i = 0
    typeTimer = setInterval(() => {
      if (i < chars.length) {
        liveTarget.value += chars[i++]
      } else {
        clearTypeTimer()
        finalizeTurn(src, dst)
      }
    }, TYPE_INTERVAL_MS)
  }

  function now() {
    return new Date().toLocaleTimeString("zh-CN", {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
    })
  }

  function langFromDirection(d: Direction): "zh" | "en" {
    return d === "cn-en" ? "zh" : "en"
  }

  // ── WebSocket ────────────────────────────────────────────
  function ensureWs(): Promise<void> {
    if (ws && ws.readyState === WebSocket.OPEN) return Promise.resolve()
    if (wsReady) return wsReady
    wsReady = new Promise<void>((resolve, reject) => {
      try {
        const sock = new WebSocket(resolveWsUrl())
        sock.binaryType = "arraybuffer"
        ws = sock
        sock.onopen = () => {
          connected.value = true
          resolve()
        }
        sock.onclose = () => {
          connected.value = false
          streaming = false
          ws = null
          wsReady = null
          if (micState.value !== "idle") resetUiToIdle()
        }
        sock.onerror = (e) => {
          connected.value = false
          reject(e)
        }
        sock.onmessage = (ev) => onServerMessage(ev.data)
      } catch (e) {
        wsReady = null
        reject(e)
      }
    })
    return wsReady
  }

  function onServerMessage(data: unknown) {
    if (typeof data !== "string") return
    let msg: ServerMessage
    try {
      msg = JSON.parse(data) as ServerMessage
    } catch {
      return
    }
    switch (msg.type) {
      case "asr_partial":
        if (micState.value !== "recording" && micState.value !== "translating") return
        if (currentSegmentId && msg.segmentId && msg.segmentId !== currentSegmentId) return
        currentSegmentId = msg.segmentId ?? currentSegmentId
        liveSource.value = msg.text ?? ""
        break
      case "asr_final":
        if (micState.value !== "recording" && micState.value !== "translating") return
        if (currentSegmentId && msg.segmentId && msg.segmentId !== currentSegmentId) return
        currentSegmentId = msg.segmentId ?? currentSegmentId
        liveSource.value = msg.text ?? liveSource.value
        lastSourceText = liveSource.value
        break
      case "translation":
        if (micState.value !== "translating") return
        if (currentSegmentId && msg.segmentId && msg.segmentId !== currentSegmentId) return
        streamTranslationOut(msg.src ?? lastSourceText, msg.dst ?? "")
        break
      case "error":
        console.error("[interpreter] server error:", msg.error)
        if (micState.value !== "idle") resetUiToIdle()
        break
    }
  }

  // ── Audio pipeline ────────────────────────────────────────
  async function ensureAudioPipeline(): Promise<void> {
    if (!audioContext) {
      const Ctor: typeof AudioContext =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
      // 16kHz matches what 讯飞 IAT expects; browser resamples mic input for us.
      audioContext = new Ctor({ sampleRate: 16000 })
    }
    if (audioContext.state === "suspended") await audioContext.resume()
    if (!workletLoaded) {
      await audioContext.audioWorklet.addModule("/pcm-worklet.js")
      workletLoaded = true
    }
    if (!micStream) {
      micStream = await navigator.mediaDevices.getUserMedia({
        audio: {
          channelCount: 1,
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true,
        },
        video: false,
      })
    }
    if (!sourceNode) sourceNode = audioContext.createMediaStreamSource(micStream)
    if (!workletNode) {
      workletNode = new AudioWorkletNode(audioContext, "pcm-processor", {
        numberOfInputs: 1,
        numberOfOutputs: 0,
        channelCount: 1,
        channelCountMode: "explicit",
        channelInterpretation: "speakers",
      })
      workletNode.port.onmessage = (ev) => {
        if (!streaming) return
        if (!ws || ws.readyState !== WebSocket.OPEN) return
        ws.send(ev.data as ArrayBuffer)
      }
      sourceNode.connect(workletNode)
    }
  }

  // ── Turn lifecycle ────────────────────────────────────────
  async function startRecording() {
    if (micState.value !== "idle") return
    liveSource.value = ""
    liveTarget.value = ""
    currentSegmentId = null
    lastSourceText = ""
    try {
      await ensureWs()
      await ensureAudioPipeline()
    } catch (e) {
      console.error("[interpreter] 启动失败", e)
      resetUiToIdle()
      return
    }
    const lang = langFromDirection(direction.value)
    ws!.send(JSON.stringify({ action: "start", lang }))
    streaming = true
    micState.value = "recording"
  }

  function endSegment() {
    if (micState.value !== "recording") return
    streaming = false
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ action: "end" }))
    }
    micState.value = "translating"
  }

  function finalizeTurn(src: string, dst: string) {
    if (src || dst) {
      history.value.push({ id: entryId++, source: src, target: dst, time: now() })
    }
    liveSource.value = ""
    liveTarget.value = ""
    currentSegmentId = null
    lastSourceText = ""
    micState.value = "idle"
  }

  function resetUiToIdle() {
    streaming = false
    clearTypeTimer()
    liveSource.value = ""
    liveTarget.value = ""
    currentSegmentId = null
    lastSourceText = ""
    micState.value = "idle"
  }

  // The main mic button advances the turn: idle → record → interpret → idle.
  function toggleMic() {
    if (micState.value === "idle") void startRecording()
    else if (micState.value === "recording") endSegment()
    // While translating, the button is disabled (no-op).
  }

  // Abort the current turn entirely without archiving it.
  function cancelTurn() {
    const wasActive = micState.value !== "idle"
    streaming = false
    if (wasActive && ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ action: "reset" }))
    }
    resetUiToIdle()
  }

  function setDirection(d: Direction) {
    if (d === direction.value) return
    cancelTurn()
    direction.value = d
  }

  function clearHistory() {
    history.value = []
  }

  function buildTranscriptText() {
    const lines = history.value.map(
      (e) => `[${e.time}]\n原文: ${e.source}\n译文: ${e.target}\n`,
    )
    return lines.join("\n")
  }

  function teardown() {
    streaming = false
    clearTypeTimer()
    try { workletNode?.port.close() } catch { /* noop */ }
    try { workletNode?.disconnect() } catch { /* noop */ }
    try { sourceNode?.disconnect() } catch { /* noop */ }
    try { micStream?.getTracks().forEach((t) => t.stop()) } catch { /* noop */ }
    try { void audioContext?.close() } catch { /* noop */ }
    try { ws?.close() } catch { /* noop */ }
    workletNode = null
    sourceNode = null
    micStream = null
    audioContext = null
    workletLoaded = false
    ws = null
    wsReady = null
  }

  onUnmounted(teardown)

  return {
    micState,
    direction,
    connected,
    liveSource,
    liveTarget,
    isTranslating,
    isRecording,
    isBusy,
    history,
    toggleMic,
    cancelTurn,
    setDirection,
    clearHistory,
    buildTranscriptText,
  }
}
