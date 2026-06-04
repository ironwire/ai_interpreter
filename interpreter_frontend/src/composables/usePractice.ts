import { computed, onUnmounted, ref } from "vue"
import { createVad, type VadController } from "./useVad"

// Practice supports two interaction models:
//   1. VAD on (default) — mic stays open after "开始练习"; browser VAD opens
//      the upload gate when the user starts speaking and closes it after a
//      hangover. iflytek's own vad_eos (3s) is the server-side safety net.
//   2. VAD off (VITE_PRACTICE_VAD=off) — classic push-to-talk via toggleMic;
//      kept as a fallback for noisy environments / automated tests / demos.
//
// Single source of truth is `sessionState`; `micState`/`avatarState` are
// derived projections kept around so existing UI bindings stay valid.

export type SessionState =
  | "idle"               // pre-start, or after pauseSession()
  | "listening_silent"   // mic open, VAD waiting for voice
  | "listening_voice"    // user speaking, PCM streaming to backend
  | "thinking"           // waiting for LLM
  | "speaking"           // AI TTS in progress

export type MicState = "idle" | "recording" | "processing"
export type AvatarState = "idle" | "speaking" | "listening"

export interface Exchange {
  id: number
  ai?: string
  user?: string
  suggestion?: string
  note?: string
}

export interface PracticeSessionConfig {
  mode: string
  topic: string
  persona: string
  level: string
}

interface ServerMessage {
  type: "asr_partial" | "asr_final" | "ai_reply" | "hint" | "error"
  segmentId?: string
  lang?: string
  text?: string
  reply?: string
  correction?: string
  note?: string
  error?: string
}

function resolveWsUrl(): string {
  const override = (import.meta.env as { VITE_PRACTICE_WS_URL?: string }).VITE_PRACTICE_WS_URL
  if (override) return override
  const scheme = location.protocol === "https:" ? "wss" : "ws"
  return `${scheme}://${location.host}/ws/practice`
}

// Read once at module load — flipping a Vite env var requires a reload anyway.
const VAD_ENABLED =
  ((import.meta.env as { VITE_PRACTICE_VAD?: string }).VITE_PRACTICE_VAD ?? "on")
    .toLowerCase() !== "off"

export function usePractice() {
  const sessionState = ref<SessionState>("idle")
  const caption = ref("")
  const userLive = ref("")
  const connected = ref(false)
  const history = ref<Exchange[]>([])
  const lastFeedback = ref<Exchange | null>(null)
  const lastHint = ref("")

  // Derived projections for UI that still thinks in terms of mic/avatar.
  const micState = computed<MicState>(() => {
    switch (sessionState.value) {
      case "listening_voice": return "recording"
      case "thinking":        return "processing"
      default:                return "idle"
    }
  })
  const avatarState = computed<AvatarState>(() => {
    switch (sessionState.value) {
      case "speaking":         return "speaking"
      case "listening_silent":
      case "listening_voice":  return "listening"
      default:                 return "idle"
    }
  })
  const isRecording = computed(() => sessionState.value === "listening_voice")
  const vadEnabled = VAD_ENABLED

  let exId = 0

  // Long-lived resources, created lazily on session start and reused.
  let ws: WebSocket | null = null
  let wsReady: Promise<void> | null = null
  let audioContext: AudioContext | null = null
  let micStream: MediaStream | null = null
  let sourceNode: MediaStreamAudioSourceNode | null = null
  let workletNode: AudioWorkletNode | null = null
  let workletLoaded = false
  let vad: VadController | null = null

  // Per-turn state.
  let streaming = false                 // gate forwarding worklet PCM into ws
  let currentSegmentId: string | null = null
  let lastUserText = ""
  let pendingUserExchangeId: number | null = null
  let typeTimer: ReturnType<typeof setInterval> | null = null
  let currentUtterance: SpeechSynthesisUtterance | null = null
  const TYPE_INTERVAL_MS = 32

  function clearTypeTimer() {
    if (typeTimer) {
      clearInterval(typeTimer)
      typeTimer = null
    }
  }

  function stopSpeaking() {
    clearTypeTimer()
    try { window.speechSynthesis?.cancel() } catch { /* noop */ }
    currentUtterance = null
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
    try { msg = JSON.parse(data) as ServerMessage } catch { return }
    switch (msg.type) {
      case "asr_partial":
        if (sessionState.value !== "listening_voice" && sessionState.value !== "thinking") return
        if (currentSegmentId && msg.segmentId && msg.segmentId !== currentSegmentId) return
        currentSegmentId = msg.segmentId ?? currentSegmentId
        userLive.value = msg.text ?? ""
        break
      case "asr_final":
        if (sessionState.value !== "listening_voice" && sessionState.value !== "thinking") return
        if (currentSegmentId && msg.segmentId && msg.segmentId !== currentSegmentId) return
        currentSegmentId = msg.segmentId ?? currentSegmentId
        userLive.value = msg.text ?? userLive.value
        lastUserText = userLive.value
        if (lastUserText) {
          const ex: Exchange = { id: exId++, user: lastUserText }
          history.value.push(ex)
          pendingUserExchangeId = ex.id
        }
        // 讯飞 vad_eos 兜底自动 final 时，前端可能还在 listening_voice；补上切换
        streaming = false
        if (sessionState.value === "listening_voice") sessionState.value = "thinking"
        break
      case "ai_reply":
        applyAiReply(msg.reply ?? "", msg.correction ?? "", msg.note ?? "")
        break
      case "hint":
        lastHint.value = msg.note ?? ""
        break
      case "error":
        console.error("[practice] server error:", msg.error)
        if (sessionState.value === "thinking" || sessionState.value === "listening_voice") {
          streaming = false
          userLive.value = ""
          sessionState.value = vadEnabled ? "listening_silent" : "idle"
        }
        break
    }
  }

  // Attach correction/note to the pending user exchange, then queue the AI turn.
  function applyAiReply(reply: string, correction: string, note: string) {
    if (pendingUserExchangeId !== null) {
      const idx = history.value.findIndex((e) => e.id === pendingUserExchangeId)
      if (idx >= 0 && correction) {
        const trimmed = correction.trim()
        if (trimmed && trimmed.toLowerCase() !== (lastUserText || "").trim().toLowerCase()) {
          history.value[idx] = { ...history.value[idx], suggestion: trimmed, note: note || "" }
          lastFeedback.value = history.value[idx]
        } else {
          lastFeedback.value = null
        }
      }
      pendingUserExchangeId = null
    }
    userLive.value = ""
    if (reply) speakAi(reply)
    else sessionState.value = vadEnabled ? "listening_silent" : "idle"
  }

  // Drive both the typewriter caption and the browser TTS in parallel.
  function speakAi(text: string) {
    stopSpeaking()
    history.value.push({ id: exId++, ai: text })
    sessionState.value = "speaking"
    // 关闭 VAD，避免扬声器外放的 TTS 被判成用户开口
    vad?.pause()
    caption.value = ""
    const chars = [...text]
    let i = 0
    typeTimer = setInterval(() => {
      if (i < chars.length) caption.value += chars[i++]
      else clearTypeTimer()
    }, TYPE_INTERVAL_MS)

    const done = () => {
      if (sessionState.value !== "speaking") return
      sessionState.value = vadEnabled ? "listening_silent" : "idle"
      vad?.resume()
    }
    try {
      const synth = window.speechSynthesis
      if (synth) {
        const utter = new SpeechSynthesisUtterance(text)
        utter.lang = "en-US"
        utter.rate = 1
        utter.onend = () => {
          if (currentUtterance === utter) { currentUtterance = null; done() }
        }
        utter.onerror = utter.onend
        currentUtterance = utter
        synth.speak(utter)
      } else {
        // No TTS support — leave the avatar speaking long enough to read.
        setTimeout(done, Math.max(1500, chars.length * TYPE_INTERVAL_MS + 400))
      }
    } catch {
      done()
    }
  }

  // ── Audio pipeline ───────────────────────────────────────
  async function ensureAudioPipeline(): Promise<void> {
    if (!audioContext) {
      const Ctor: typeof AudioContext =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext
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

  // ── VAD wiring ───────────────────────────────────────────
  function attachVad() {
    if (!vadEnabled || vad || !audioContext || !sourceNode) return
    vad = createVad({
      onVoiceStart: () => {
        if (sessionState.value !== "listening_silent") return
        if (!ws || ws.readyState !== WebSocket.OPEN) return
        userLive.value = ""
        currentSegmentId = null
        ws.send(JSON.stringify({ action: "reset" }))
        streaming = true
        sessionState.value = "listening_voice"
      },
      onVoiceEnd: () => {
        if (sessionState.value !== "listening_voice") return
        streaming = false
        if (ws && ws.readyState === WebSocket.OPEN) {
          ws.send(JSON.stringify({ action: "end" }))
        }
        sessionState.value = "thinking"
      },
    })
    vad.attach(audioContext, sourceNode)
  }

  function detachVad() {
    if (vad) { vad.teardown(); vad = null }
  }

  // ── Public actions ───────────────────────────────────────

  // Start (or restart) a practice session with the chosen config. The backend
  // will kick off the conversation, so the first ai_reply arrives unprompted.
  async function start(cfg: PracticeSessionConfig) {
    history.value = []
    lastFeedback.value = null
    caption.value = ""
    userLive.value = ""
    currentSegmentId = null
    lastUserText = ""
    pendingUserExchangeId = null
    try {
      await ensureWs()
      await ensureAudioPipeline()
    } catch (e) {
      console.error("[practice] 启动失败", e)
      return
    }
    ws!.send(JSON.stringify({ action: "start", ...cfg }))
    if (vadEnabled) {
      attachVad()
      // kickoff 的 ai_reply 到达后 speakAi 会把状态推进到 speaking
      sessionState.value = "listening_silent"
    } else {
      sessionState.value = "idle"
    }
  }

  // ── VAD-off path: classic push-to-talk ───────────────────
  async function startRecording() {
    if (vadEnabled) return
    if (sessionState.value !== "idle") return
    stopSpeaking()
    userLive.value = ""
    currentSegmentId = null
    try {
      await ensureWs()
      await ensureAudioPipeline()
    } catch (e) {
      console.error("[practice] 录音启动失败", e)
      return
    }
    ws!.send(JSON.stringify({ action: "reset" }))
    streaming = true
    sessionState.value = "listening_voice"
  }

  function endUtterance() {
    if (vadEnabled) return
    if (sessionState.value !== "listening_voice") return
    streaming = false
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ action: "end" }))
    }
    sessionState.value = "thinking"
  }

  function toggleMic() {
    // 仅在 VAD-off 模式下有效；VAD-on 时 UI 不会调用此函数
    if (sessionState.value === "idle") void startRecording()
    else if (sessionState.value === "listening_voice") endUtterance()
  }

  // ── VAD-on path: 暂停 / 恢复会话 ─────────────────────────
  function pauseSession() {
    streaming = false
    detachVad()
    sessionState.value = "idle"
  }

  async function resumeSession() {
    if (!vadEnabled) return
    try {
      await ensureAudioPipeline()
    } catch (e) {
      console.error("[practice] 恢复失败", e)
      return
    }
    attachVad()
    sessionState.value = "listening_silent"
  }

  function nextTopic() {
    stopSpeaking()
    streaming = false
    userLive.value = ""
    caption.value = ""
    lastFeedback.value = null
    currentSegmentId = null
    pendingUserExchangeId = null
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ action: "next_topic" }))
    }
    // kickoff 的 ai_reply 会再次接管为 speaking；先回到默认监听态
    sessionState.value = vadEnabled ? "listening_silent" : "idle"
  }

  function requestHint() {
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ action: "hint" }))
    }
  }

  function teardown() {
    streaming = false
    stopSpeaking()
    detachVad()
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
    sessionState,
    micState,
    avatarState,
    caption,
    userLive,
    connected,
    history,
    lastFeedback,
    lastHint,
    isRecording,
    vadEnabled,
    start,
    toggleMic,
    pauseSession,
    resumeSession,
    nextTopic,
    requestHint,
  }
}
