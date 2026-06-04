<script setup lang="ts">
import { computed } from "vue"
import {
  ArrowLeftRight,
  Check,
  Copy,
  Download,
  Loader2,
  Mic,
  Trash2,
} from "lucide-vue-next"
import AudioWave from "./AudioWave.vue"
import type { Direction, MicState } from "@/composables/useInterpreter"

const props = defineProps<{
  micState: MicState
  direction: Direction
  hasHistory: boolean
}>()

const emit = defineEmits<{
  (e: "toggle-mic"): void
  (e: "set-direction", d: Direction): void
  (e: "copy"): void
  (e: "clear"): void
  (e: "export"): void
}>()

const isRecording = computed(() => props.micState === "recording")
const isTranslating = computed(() => props.micState === "translating")

const micLabel = computed(() => {
  if (props.micState === "recording") return "结束发言并翻译"
  if (props.micState === "translating") return "正在传译"
  return "录制发言"
})

const hint = computed(() => {
  if (props.micState === "recording") return "讲话人发言中 · 点击结束本段"
  if (props.micState === "translating") return "正在译出整段…"
  return "点击麦克风录制一段发言"
})

function flip() {
  emit("set-direction", props.direction === "cn-en" ? "en-cn" : "cn-en")
}
</script>

<template>
  <div class="pointer-events-none fixed inset-x-0 bottom-0 z-30 flex flex-col items-center gap-2 px-4 pb-5 sm:pb-7">
    <!-- Phase hint -->
    <span
      class="pointer-events-none rounded-full bg-surface/90 px-3 py-1 text-xs font-medium text-surface-foreground shadow-md backdrop-blur"
    >
      {{ hint }}
    </span>

    <div
      class="pointer-events-auto flex w-full max-w-2xl items-center justify-between gap-3 rounded-full border border-border bg-card/90 px-3 py-3 shadow-2xl shadow-slate-400/20 backdrop-blur-xl sm:gap-4 sm:px-5"
    >
      <!-- Language toggle -->
      <button
        type="button"
        class="flex shrink-0 items-center gap-2 rounded-full border border-border bg-muted px-3 py-2 text-xs font-semibold text-foreground transition-colors hover:bg-border/60 disabled:cursor-not-allowed disabled:opacity-40 sm:px-4 sm:text-sm"
        :disabled="micState !== 'idle'"
        @click="flip"
      >
        <span class="hidden sm:inline">{{ direction === "cn-en" ? "中 → EN" : "EN → 中" }}</span>
        <span class="sm:hidden">{{ direction === "cn-en" ? "中→EN" : "EN→中" }}</span>
        <ArrowLeftRight :size="15" class="text-muted-foreground" />
      </button>

      <!-- Center: wave + mic -->
      <div class="flex flex-1 items-center justify-center gap-3 sm:gap-4">
        <div class="hidden w-20 sm:block">
          <AudioWave :active="isRecording" />
        </div>

        <button
          type="button"
          class="relative flex h-16 w-16 shrink-0 items-center justify-center rounded-full text-white shadow-lg transition-all duration-200 active:scale-95 disabled:cursor-not-allowed"
          :class="[
            micState === 'idle'
              ? 'bg-primary hover:bg-primary/90'
              : micState === 'recording'
                ? 'bg-danger hover:bg-red-700 animate-mic-pulse'
                : 'bg-accent',
          ]"
          :aria-label="micLabel"
          :disabled="isTranslating"
          @click="emit('toggle-mic')"
        >
          <Loader2 v-if="isTranslating" :size="26" class="animate-spin" />
          <Check v-else-if="isRecording" :size="28" />
          <Mic v-else :size="26" />
        </button>

        <div class="hidden w-20 sm:block">
          <AudioWave :active="isRecording" />
        </div>
      </div>

      <!-- Action buttons -->
      <div class="flex shrink-0 items-center gap-1">
        <button
          type="button"
          class="flex h-10 w-10 items-center justify-center rounded-full text-muted-foreground transition-colors hover:bg-muted hover:text-foreground disabled:cursor-not-allowed disabled:opacity-40"
          aria-label="复制文本"
          :disabled="!hasHistory"
          @click="emit('copy')"
        >
          <Copy :size="18" />
        </button>
        <button
          type="button"
          class="flex h-10 w-10 items-center justify-center rounded-full text-muted-foreground transition-colors hover:bg-muted hover:text-foreground disabled:cursor-not-allowed disabled:opacity-40"
          aria-label="导出记录"
          :disabled="!hasHistory"
          @click="emit('export')"
        >
          <Download :size="18" />
        </button>
        <button
          type="button"
          class="flex h-10 w-10 items-center justify-center rounded-full text-muted-foreground transition-colors hover:bg-muted hover:text-danger disabled:cursor-not-allowed disabled:opacity-40"
          aria-label="清空记录"
          :disabled="!hasHistory"
          @click="emit('clear')"
        >
          <Trash2 :size="18" />
        </button>
      </div>
    </div>
  </div>
</template>
