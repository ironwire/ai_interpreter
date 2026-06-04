<script setup lang="ts">
import { computed, nextTick, ref, watch } from "vue"
import { AudioLines, Mic, MessageSquareText, Languages } from "lucide-vue-next"
import type { Direction, MicState, TranscriptEntry } from "@/composables/useInterpreter"

const props = defineProps<{
  history: TranscriptEntry[]
  liveSource: string
  liveTarget: string
  micState: MicState
  direction: Direction
}>()

const scroller = ref<HTMLElement | null>(null)

const isRecording = computed(() => props.micState === "recording")
const isTranslating = computed(() => props.micState === "translating")
const hasLive = computed(() => props.liveSource !== "" || props.liveTarget !== "")

function scrollToBottom() {
  const el = scroller.value
  if (el) el.scrollTop = el.scrollHeight
}

watch(
  () => [props.history.length, props.liveSource, props.liveTarget],
  async () => {
    await nextTick()
    scrollToBottom()
  },
)
</script>

<template>
  <section
    class="flex min-h-0 flex-1 flex-col overflow-hidden rounded-[var(--radius-card)] border border-border bg-card shadow-xl shadow-slate-200/40"
  >
    <!-- Card header -->
    <div
      class="flex items-center justify-between border-b border-border px-5 py-3.5 sm:px-7"
    >
      <div class="flex items-center gap-2 text-sm font-medium text-foreground">
        <MessageSquareText :size="18" class="text-primary" />
        <span>交替传译</span>
      </div>
      <span
        class="rounded-full bg-muted px-3 py-1 text-xs font-medium text-muted-foreground"
      >
        {{ direction === "cn-en" ? "中文 → English" : "English → 中文" }}
      </span>
    </div>

    <!-- Transcript -->
    <div ref="scroller" class="min-h-0 flex-1 overflow-y-auto px-5 py-6 sm:px-8">
      <!-- Empty state -->
      <div
        v-if="history.length === 0 && !hasLive"
        class="flex h-full flex-col items-center justify-center text-center"
      >
        <div
          class="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-muted text-muted-foreground"
        >
          <AudioLines :size="30" />
        </div>
        <p class="text-base font-medium text-foreground">等待开始传译</p>
        <p class="mt-1 max-w-xs text-sm text-muted-foreground">
          点击麦克风录制讲话人的一段发言，松开结束后系统将译出整段内容。
        </p>
      </div>

      <!-- Transcript turns -->
      <div v-else class="flex flex-col gap-6">
        <article
          v-for="entry in history"
          :key="entry.id"
          class="animate-fade-up"
        >
          <p class="mb-1 text-xs font-medium tabular-nums text-muted-foreground">
            {{ entry.time }}
          </p>
          <p class="text-base leading-relaxed text-muted-foreground sm:text-lg">
            {{ entry.source }}
          </p>
          <p
            class="mt-1.5 text-xl font-semibold leading-relaxed text-foreground sm:text-2xl"
          >
            {{ entry.target }}
          </p>
        </article>

        <!-- Active turn -->
        <article v-if="hasLive" class="animate-fade-up">
          <!-- Phase label -->
          <p
            v-if="isRecording"
            class="mb-1 flex items-center gap-1.5 text-xs font-medium text-danger"
          >
            <span class="relative flex h-2 w-2">
              <span
                class="absolute inline-flex h-full w-full animate-ping rounded-full bg-danger opacity-75"
              />
              <span class="relative inline-flex h-2 w-2 rounded-full bg-danger" />
            </span>
            <Mic :size="13" />
            正在录音…
          </p>
          <p
            v-else-if="isTranslating"
            class="mb-1 flex items-center gap-1.5 text-xs font-medium text-accent"
          >
            <Languages :size="13" class="animate-pulse" />
            正在传译整段…
          </p>

          <!-- Source segment (captured during recording) -->
          <p class="text-base leading-relaxed text-muted-foreground sm:text-lg">
            {{ liveSource
            }}<span
              v-if="isRecording"
              class="animate-caret ml-0.5 inline-block h-[1.05em] w-[2px] translate-y-0.5 bg-danger align-middle"
            />
          </p>

          <!-- Interpreted output (only appears in translating phase) -->
          <p
            v-if="isTranslating || liveTarget"
            class="mt-1.5 text-xl font-semibold leading-relaxed text-foreground sm:text-2xl"
          >
            {{ liveTarget
            }}<span
              v-if="isTranslating"
              class="animate-caret ml-0.5 inline-block h-[1.1em] w-[2px] translate-y-0.5 bg-primary align-middle"
            />
          </p>
        </article>
      </div>
    </div>
  </section>
</template>
