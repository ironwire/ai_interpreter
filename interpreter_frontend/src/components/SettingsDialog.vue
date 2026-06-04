<script setup lang="ts">
import { ref, watch } from "vue"
import { KeyRound, Plus, Tags, X } from "lucide-vue-next"

const props = defineProps<{
  open: boolean
  apiKey: string
  hotwords: string[]
}>()

const emit = defineEmits<{
  (e: "close"): void
  (e: "save", payload: { apiKey: string; hotwords: string[] }): void
}>()

const localKey = ref(props.apiKey)
const localHotwords = ref<string[]>([...props.hotwords])
const newWord = ref("")

watch(
  () => props.open,
  (v) => {
    if (v) {
      localKey.value = props.apiKey
      localHotwords.value = [...props.hotwords]
      newWord.value = ""
    }
  },
)

function addWord() {
  const w = newWord.value.trim()
  if (w && !localHotwords.value.includes(w)) {
    localHotwords.value.push(w)
  }
  newWord.value = ""
}

function removeWord(w: string) {
  localHotwords.value = localHotwords.value.filter((x) => x !== w)
}

function save() {
  emit("save", { apiKey: localKey.value.trim(), hotwords: localHotwords.value })
}
</script>

<template>
  <Transition name="fade">
    <div
      v-if="open"
      class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4 backdrop-blur-sm"
      @click.self="emit('close')"
    >
      <div
        class="w-full max-w-md overflow-hidden rounded-3xl border border-border bg-card shadow-2xl"
        role="dialog"
        aria-modal="true"
        aria-labelledby="settings-title"
      >
        <div class="flex items-center justify-between border-b border-border px-6 py-4">
          <h2 id="settings-title" class="text-base font-semibold">设置</h2>
          <button
            type="button"
            class="flex h-8 w-8 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
            aria-label="关闭"
            @click="emit('close')"
          >
            <X :size="18" />
          </button>
        </div>

        <div class="max-h-[60vh] overflow-y-auto px-6 py-5">
          <!-- API Key -->
          <div class="mb-6">
            <label
              for="api-key"
              class="mb-1.5 flex items-center gap-1.5 text-sm font-medium text-foreground"
            >
              <KeyRound :size="15" class="text-primary" /> API 密钥
            </label>
            <input
              id="api-key"
              v-model="localKey"
              type="password"
              placeholder="sk-..."
              class="w-full rounded-xl border border-border bg-muted px-3.5 py-2.5 text-sm outline-none transition-colors focus:border-primary focus:bg-card"
            />
            <p class="mt-1.5 text-xs text-muted-foreground">
              用于连接语音识别与翻译服务，密钥仅保存在本地浏览器中。
            </p>
          </div>

          <!-- Hotwords -->
          <div>
            <label
              class="mb-1.5 flex items-center gap-1.5 text-sm font-medium text-foreground"
            >
              <Tags :size="15" class="text-primary" /> 热词管理
            </label>
            <div class="flex gap-2">
              <input
                v-model="newWord"
                type="text"
                placeholder="添加专有名词，如品牌、人名"
                class="w-full rounded-xl border border-border bg-muted px-3.5 py-2.5 text-sm outline-none transition-colors focus:border-primary focus:bg-card"
                @keydown.enter.prevent="addWord"
              />
              <button
                type="button"
                class="flex shrink-0 items-center justify-center rounded-xl bg-primary px-3 text-primary-foreground transition-colors hover:bg-blue-900"
                aria-label="添加热词"
                @click="addWord"
              >
                <Plus :size="18" />
              </button>
            </div>

            <div v-if="localHotwords.length" class="mt-3 flex flex-wrap gap-2">
              <span
                v-for="w in localHotwords"
                :key="w"
                class="flex items-center gap-1 rounded-full bg-muted px-3 py-1 text-xs font-medium text-foreground"
              >
                {{ w }}
                <button
                  type="button"
                  class="text-muted-foreground transition-colors hover:text-danger"
                  :aria-label="`移除 ${w}`"
                  @click="removeWord(w)"
                >
                  <X :size="13" />
                </button>
              </span>
            </div>
            <p v-else class="mt-2 text-xs text-muted-foreground">
              暂无热词。添加后可提升专业术语的识别准确率。
            </p>
          </div>
        </div>

        <div class="flex justify-end gap-2 border-t border-border px-6 py-4">
          <button
            type="button"
            class="rounded-xl border border-border bg-card px-4 py-2 text-sm font-medium text-foreground transition-colors hover:bg-muted"
            @click="emit('close')"
          >
            取消
          </button>
          <button
            type="button"
            class="rounded-xl bg-primary px-4 py-2 text-sm font-medium text-primary-foreground transition-colors hover:bg-blue-900"
            @click="save"
          >
            保存
          </button>
        </div>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
