<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue"
import { useRouter } from "vue-router"
import AppHeader from "../components/AppHeader.vue"
import TranslationStage from "../components/TranslationStage.vue"
import ControlBar from "../components/ControlBar.vue"
import SettingsDialog from "../components/SettingsDialog.vue"
import { useInterpreter, type Direction } from "../composables/useInterpreter"
import { useToast } from "../composables/useToast"

const router = useRouter()
const { toast } = useToast()

const {
  micState,
  direction,
  liveSource,
  liveTarget,
  history,
  toggleMic,
  setDirection,
  clearHistory,
  buildTranscriptText,
} = useInterpreter()

const hasHistory = computed(() => history.value.length > 0)

// Session timer
const seconds = ref(0)
let timer: ReturnType<typeof setInterval> | null = null
onMounted(() => {
  timer = setInterval(() => seconds.value++, 1000)
})
onUnmounted(() => {
  if (timer) clearInterval(timer)
})
const elapsed = computed(() => {
  const m = Math.floor(seconds.value / 60)
    .toString()
    .padStart(2, "0")
  const s = (seconds.value % 60).toString().padStart(2, "0")
  return `${m}:${s}`
})

// Settings state
const settingsOpen = ref(false)
const apiKey = ref(localStorage.getItem("ll_api_key") ?? "")
const hotwords = ref<string[]>(
  JSON.parse(localStorage.getItem("ll_hotwords") ?? "[]"),
)

function saveSettings(payload: { apiKey: string; hotwords: string[] }) {
  apiKey.value = payload.apiKey
  hotwords.value = payload.hotwords
  localStorage.setItem("ll_api_key", payload.apiKey)
  localStorage.setItem("ll_hotwords", JSON.stringify(payload.hotwords))
  settingsOpen.value = false
  toast("设置已保存")
}

async function copyText() {
  try {
    await navigator.clipboard.writeText(buildTranscriptText())
    toast("已复制到剪贴板")
  } catch {
    toast("复制失败")
  }
}

function exportTranscript() {
  const blob = new Blob([buildTranscriptText()], {
    type: "text/plain;charset=utf-8",
  })
  const url = URL.createObjectURL(blob)
  const a = document.createElement("a")
  a.href = url
  a.download = `会议记录-${new Date().toISOString().slice(0, 10)}.txt`
  a.click()
  URL.revokeObjectURL(url)
  toast("会议记录已导出")
}

function handleClear() {
  clearHistory()
  toast("已清空记录")
}

function handleDirection(d: Direction) {
  setDirection(d)
}

function endSession() {
  router.push("/dashboard")
}
</script>

<template>
  <div class="flex h-screen flex-col bg-background bg-gradient-app">
    <AppHeader
      :elapsed="elapsed"
      @open-settings="settingsOpen = true"
      @end-session="endSession"
    />

    <main
      class="mx-auto flex w-full max-w-4xl flex-1 flex-col overflow-hidden px-4 pb-32 pt-5 sm:px-6 sm:pt-7"
    >
      <TranslationStage
        :history="history"
        :live-source="liveSource"
        :live-target="liveTarget"
        :mic-state="micState"
        :direction="direction"
      />
    </main>

    <ControlBar
      :mic-state="micState"
      :direction="direction"
      :has-history="hasHistory"
      @toggle-mic="toggleMic"
      @set-direction="handleDirection"
      @copy="copyText"
      @clear="handleClear"
      @export="exportTranscript"
    />

    <SettingsDialog
      :open="settingsOpen"
      :api-key="apiKey"
      :hotwords="hotwords"
      @close="settingsOpen = false"
      @save="saveSettings"
    />
  </div>
</template>
