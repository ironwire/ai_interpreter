<script setup lang="ts">
import { computed, ref, watch } from "vue"
import { useRouter } from "vue-router"
import {
  Mic,
  MicOff,
  Square,
  Loader2,
  SkipForward,
  Lightbulb,
  Shuffle,
  Captions,
  CaptionsOff,
  LogOut,
  Clock,
  MessageSquareText,
  X,
  Sparkles,
} from "lucide-vue-next"
import PracticeStartModal from "../components/PracticeStartModal.vue"
import { usePractice } from "../composables/usePractice"
import { useToast } from "../composables/useToast"

const router = useRouter()
const { toast, toastInfo } = useToast()

const {
  sessionState,
  micState,
  avatarState,
  caption,
  userLive,
  history,
  lastFeedback,
  lastHint,
  vadEnabled,
  start,
  toggleMic,
  pauseSession,
  resumeSession,
  nextTopic,
  requestHint,
} = usePractice()

const started = ref(false)
const session = ref({ mode: "free", topic: "日常生活", persona: "alex", level: "intermediate" })
const showCaption = ref(true)
const drawerOpen = ref(false)
const hintPending = ref(false)

const seconds = ref(0)
let timer: ReturnType<typeof setInterval> | null = null

const topicLabel = computed(() => {
  const m = { free: "自由对话", topic: "主题对话", pron: "发音专项" }[session.value.mode] ?? "自由对话"
  return session.value.mode === "topic" ? `${session.value.topic} · ${m}` : m
})

const elapsed = computed(() => {
  const mm = Math.floor(seconds.value / 60).toString().padStart(2, "0")
  const ss = (seconds.value % 60).toString().padStart(2, "0")
  return `${mm}:${ss}`
})

const statusLabel = computed(() => {
  switch (sessionState.value) {
    case "speaking":         return "AI 正在说话…"
    case "listening_voice":  return "正在聆听…"
    case "thinking":         return "分析中…"
    case "listening_silent": return "请开口说话"
    default:                 return vadEnabled ? "会话已暂停" : "轮到你了，点击麦克风"
  }
})

async function onStart(payload: typeof session.value) {
  session.value = payload
  started.value = true
  timer = setInterval(() => seconds.value++, 1000)
  await start(payload)
}

function endSession() {
  if (timer) clearInterval(timer)
  router.push("/dashboard")
}

function giveHint() {
  hintPending.value = true
  requestHint()
}

// Hints arrive asynchronously through the LLM; surface them as a toast.
watch(lastHint, (v) => {
  if (!v) return
  if (hintPending.value) {
    toastInfo(v)
    hintPending.value = false
  }
})

function handleNext() {
  nextTopic()
  toast("已切换话题")
}

function togglePause() {
  if (sessionState.value === "idle") {
    void resumeSession()
    toast("已恢复会话")
  } else {
    pauseSession()
    toast("已暂停会话")
  }
}
</script>

<template>
  <!-- Start modal -->
  <PracticeStartModal v-if="!started" @start="onStart" @close="router.push('/dashboard')" />

  <div v-else class="flex h-screen flex-col bg-background bg-gradient-app">
    <!-- Top bar -->
    <header class="flex items-center justify-between border-b border-border/60 bg-card/70 px-4 py-3 backdrop-blur-md sm:px-6">
      <div class="leading-tight">
        <h1 class="text-base font-semibold sm:text-lg">口语练习</h1>
        <p class="text-xs text-muted-foreground">{{ topicLabel }}</p>
      </div>
      <div class="flex items-center gap-2 sm:gap-3">
        <!-- 常驻麦克风状态指示 -->
        <div
          v-if="vadEnabled"
          class="hidden items-center gap-1.5 rounded-full border px-3 py-1.5 text-xs font-medium sm:flex"
          :class="
            sessionState === 'listening_voice'
              ? 'border-danger/40 bg-danger/10 text-danger'
              : sessionState === 'listening_silent'
                ? 'border-accent/40 bg-accent/10 text-accent'
                : sessionState === 'idle'
                  ? 'border-border bg-muted text-muted-foreground'
                  : 'border-border bg-card text-muted-foreground'
          "
        >
          <component :is="sessionState === 'idle' ? MicOff : Mic" :size="13" />
          <span>
            {{ sessionState === 'listening_voice' ? '收音中' :
               sessionState === 'listening_silent' ? '麦克风开' :
               sessionState === 'idle' ? '已暂停' :
               sessionState === 'speaking' ? 'AI 说话' : '分析中' }}
          </span>
        </div>
        <div class="flex items-center gap-1.5 rounded-full border border-border bg-muted px-3 py-1.5 font-mono text-xs font-medium tabular-nums">
          <Clock :size="14" class="text-accent" />
          {{ elapsed }}
        </div>
        <button
          class="flex h-10 w-10 items-center justify-center rounded-xl border border-border bg-card text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
          aria-label="对话记录"
          @click="drawerOpen = true"
        >
          <MessageSquareText :size="18" />
        </button>
        <button
          class="flex items-center gap-1.5 rounded-xl border border-danger/30 bg-danger/10 px-3 py-2 text-sm font-medium text-danger transition-colors hover:bg-danger/20"
          @click="endSession"
        >
          <LogOut :size="16" />
          <span class="hidden sm:inline">结束</span>
        </button>
      </div>
    </header>

    <!-- Main -->
    <main class="mx-auto flex w-full max-w-2xl flex-1 flex-col items-center overflow-y-auto px-4 pb-44 pt-8 sm:px-6">
      <!-- Avatar -->
      <div class="relative flex h-44 w-44 items-center justify-center">
        <!-- speaking rings -->
        <template v-if="avatarState === 'speaking'">
          <span class="absolute h-full w-full rounded-full border-2 border-accent/50 animate-ring-out"></span>
          <span class="absolute h-full w-full rounded-full border-2 border-accent/40 animate-ring-out" style="animation-delay: 0.6s"></span>
        </template>
        <div
          class="relative h-36 w-36 overflow-hidden rounded-full border-4 shadow-2xl transition-colors"
          :class="
            avatarState === 'listening'
              ? 'border-accent animate-mic-pulse'
              : avatarState === 'speaking'
                ? 'border-accent'
                : 'border-primary/60 animate-breathe'
          "
        >
          <img src="/avatar-alex.png" alt="AI 伙伴 Alex" class="h-full w-full object-cover" />
        </div>
      </div>

      <div class="mt-4 flex items-center gap-2">
        <h2 class="text-lg font-semibold">Alex</h2>
        <span class="rounded-full bg-accent/15 px-2 py-0.5 text-xs font-medium text-accent">你的英语伙伴</span>
      </div>
      <p class="mt-1 text-sm text-muted-foreground">{{ statusLabel }}</p>

      <!-- Caption -->
      <div class="mt-5 flex w-full flex-col items-center">
        <button
          class="mb-2 inline-flex items-center gap-1.5 rounded-full border border-border bg-card px-2.5 py-1 text-xs text-muted-foreground transition-colors hover:text-foreground"
          @click="showCaption = !showCaption"
        >
          <component :is="showCaption ? Captions : CaptionsOff" :size="14" />
          {{ showCaption ? "字幕开" : "字幕关" }}
        </button>
        <p
          v-if="showCaption && caption"
          class="glass min-h-[3rem] w-full rounded-2xl px-4 py-3 text-center text-base leading-relaxed text-foreground"
        >
          {{ caption }}<span v-if="avatarState === 'speaking'" class="animate-caret">|</span>
        </p>
      </div>

      <!-- User live transcription -->
      <div v-if="micState !== 'idle' || userLive" class="mt-5 w-full">
        <p class="mb-1.5 text-xs font-medium text-muted-foreground">你说：</p>
        <div class="rounded-2xl border border-accent/30 bg-accent/5 px-4 py-3 text-base leading-relaxed">
          <span v-if="userLive">{{ userLive }}</span>
          <span v-else class="text-muted-foreground">聆听中…</span>
          <span v-if="micState === 'recording'" class="animate-caret">|</span>
        </div>
      </div>

      <!-- Feedback card -->
      <div
        v-if="lastFeedback?.suggestion"
        class="animate-fade-up mt-4 w-full rounded-2xl border border-border bg-card p-4"
      >
        <div class="mb-2 flex items-center gap-1.5 text-sm font-semibold text-primary">
          <Sparkles :size="15" />
          表达建议
        </div>
        <p class="text-sm text-muted-foreground line-through">{{ lastFeedback.user }}</p>
        <p class="mt-1.5 rounded-lg bg-success/10 px-2.5 py-1.5 text-sm font-medium text-success">
          {{ lastFeedback.suggestion }}
        </p>
        <p v-if="lastFeedback.note" class="mt-2 text-xs leading-relaxed text-muted-foreground">
          {{ lastFeedback.note }}
        </p>
      </div>
    </main>

    <!-- Bottom controls -->
    <div class="fixed inset-x-0 bottom-0 z-30">
      <!-- Topic bar -->
      <div class="mx-auto mb-2 flex w-fit items-center gap-2 rounded-full border border-border bg-card/80 px-4 py-1.5 text-xs text-muted-foreground backdrop-blur-md">
        <span>话题：{{ topicLabel }}</span>
        <button class="text-primary transition-colors hover:text-accent" aria-label="切换话题" @click="handleNext">
          <Shuffle :size="14" />
        </button>
      </div>

      <div class="border-t border-border/60 bg-card/80 px-4 py-4 backdrop-blur-md">
        <div class="mx-auto flex max-w-md items-center justify-between">
          <!-- Skip / next -->
          <button
            class="flex flex-col items-center gap-1 text-muted-foreground transition-colors hover:text-foreground"
            @click="handleNext"
          >
            <span class="flex h-12 w-12 items-center justify-center rounded-full border border-border bg-card">
              <SkipForward :size="20" />
            </span>
            <span class="text-[11px]">下一话题</span>
          </button>

          <!-- Mic / status badge -->
          <button
            v-if="vadEnabled"
            class="relative flex h-20 w-20 items-center justify-center rounded-full text-white shadow-xl transition-transform active:scale-95 disabled:opacity-70"
            :class="
              sessionState === 'listening_voice'
                ? 'bg-danger animate-mic-pulse'
                : sessionState === 'thinking'
                  ? 'bg-muted-foreground'
                  : sessionState === 'speaking'
                    ? 'bg-accent'
                    : sessionState === 'idle'
                      ? 'bg-muted text-muted-foreground'
                      : 'bg-primary animate-breathe'
            "
            :disabled="sessionState === 'thinking' || sessionState === 'speaking'"
            :aria-label="sessionState === 'idle' ? '恢复会话' : '暂停会话'"
            @click="togglePause"
          >
            <Loader2 v-if="sessionState === 'thinking'" :size="30" class="animate-spin" />
            <MicOff v-else-if="sessionState === 'idle'" :size="28" />
            <Mic v-else :size="30" />
          </button>

          <!-- Mic (push-to-talk fallback) -->
          <button
            v-else
            class="relative flex h-20 w-20 items-center justify-center rounded-full text-white shadow-xl transition-transform active:scale-95 disabled:opacity-70"
            :class="
              micState === 'recording'
                ? 'bg-danger animate-mic-pulse'
                : micState === 'processing'
                  ? 'bg-muted-foreground'
                  : 'bg-primary'
            "
            :disabled="micState === 'processing' || avatarState === 'speaking'"
            @click="toggleMic"
          >
            <Loader2 v-if="micState === 'processing'" :size="30" class="animate-spin" />
            <Square v-else-if="micState === 'recording'" :size="26" />
            <Mic v-else :size="30" />
          </button>

          <!-- Hint -->
          <button
            class="flex flex-col items-center gap-1 text-muted-foreground transition-colors hover:text-foreground"
            @click="giveHint"
          >
            <span class="flex h-12 w-12 items-center justify-center rounded-full border border-border bg-card">
              <Lightbulb :size="20" />
            </span>
            <span class="text-[11px]">给点提示</span>
          </button>
        </div>
      </div>
    </div>

    <!-- History drawer -->
    <Transition name="drawer">
      <div v-if="drawerOpen" class="fixed inset-0 z-40 flex justify-end">
        <div class="absolute inset-0 bg-black/50" @click="drawerOpen = false"></div>
        <aside class="relative flex h-full w-full max-w-sm flex-col bg-card shadow-2xl">
          <div class="flex items-center justify-between border-b border-border px-5 py-4">
            <h3 class="font-semibold">对话记录</h3>
            <button class="text-muted-foreground hover:text-foreground" aria-label="关闭" @click="drawerOpen = false">
              <X :size="20" />
            </button>
          </div>
          <div class="flex-1 space-y-4 overflow-y-auto px-5 py-4">
            <p v-if="!history.length" class="mt-10 text-center text-sm text-muted-foreground">暂无对话记录</p>
            <template v-for="ex in history" :key="ex.id">
              <!-- AI bubble (left) -->
              <div v-if="ex.ai" class="flex justify-start">
                <div class="max-w-[80%] rounded-2xl rounded-tl-sm bg-muted px-3.5 py-2.5 text-sm leading-relaxed">
                  {{ ex.ai }}
                </div>
              </div>
              <!-- User bubble (right) -->
              <div v-if="ex.user" class="flex flex-col items-end">
                <div class="max-w-[80%] rounded-2xl rounded-tr-sm bg-primary px-3.5 py-2.5 text-sm leading-relaxed text-primary-foreground">
                  {{ ex.user }}
                </div>
                <span v-if="ex.suggestion" class="mt-1 inline-flex items-center gap-1 rounded-full bg-success/15 px-2 py-0.5 text-[11px] text-success">
                  <Sparkles :size="11" /> 已优化建议
                </span>
              </div>
            </template>
          </div>
        </aside>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.drawer-enter-active,
.drawer-leave-active {
  transition: opacity 0.25s ease;
}
.drawer-enter-from,
.drawer-leave-to {
  opacity: 0;
}
</style>
