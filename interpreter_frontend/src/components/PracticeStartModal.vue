<script setup lang="ts">
import { ref } from "vue"
import { MessageCircle, ListChecks, Target, Check, X } from "lucide-vue-next"

const emit = defineEmits<{
  (e: "start", payload: { mode: string; topic: string; persona: string; level: string }): void
  (e: "close"): void
}>()

const modes = [
  { id: "free", icon: MessageCircle, label: "自由对话", desc: "随心畅聊" },
  { id: "topic", icon: ListChecks, label: "主题对话", desc: "围绕话题展开" },
  { id: "pron", icon: Target, label: "发音专项", desc: "聚焦发音纠正" },
]
const topics = ["旅行", "商务", "日常生活", "新闻热点"]
const personas = [
  { id: "alex", name: "Alex", role: "亲切耐心", img: "/avatar-alex.png" },
  { id: "mia", name: "Mia", role: "活泼健谈", img: "/avatar-alex.png" },
]
const levels = [
  { id: "beginner", label: "初级" },
  { id: "intermediate", label: "中级" },
  { id: "advanced", label: "高级" },
]

const mode = ref("free")
const topic = ref("日常生活")
const persona = ref("alex")
const level = ref("intermediate")

function start() {
  emit("start", { mode: mode.value, topic: topic.value, persona: persona.value, level: level.value })
}
</script>

<template>
  <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-sm">
    <div class="glass w-full max-w-lg rounded-2xl p-6 shadow-2xl sm:p-7">
      <div class="mb-5 flex items-center justify-between">
        <h2 class="text-xl font-bold tracking-tight">开始口语练习</h2>
        <button class="text-muted-foreground hover:text-foreground" aria-label="关闭" @click="emit('close')">
          <X :size="20" />
        </button>
      </div>

      <!-- Mode -->
      <p class="mb-2 text-sm font-medium">对话模式</p>
      <div class="grid grid-cols-3 gap-2">
        <button
          v-for="m in modes"
          :key="m.id"
          type="button"
          class="flex flex-col items-center gap-1.5 rounded-xl border px-3 py-3 text-center transition-colors"
          :class="mode === m.id ? 'border-primary bg-primary/10' : 'border-border bg-card hover:bg-muted'"
          @click="mode = m.id"
        >
          <component :is="m.icon" :size="20" :class="mode === m.id ? 'text-primary' : 'text-muted-foreground'" />
          <span class="text-sm font-medium">{{ m.label }}</span>
          <span class="text-[11px] text-muted-foreground">{{ m.desc }}</span>
        </button>
      </div>

      <!-- Topic (only for topic mode) -->
      <div v-if="mode === 'topic'" class="mt-4">
        <p class="mb-2 text-sm font-medium">选择话题</p>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="t in topics"
            :key="t"
            type="button"
            class="rounded-full border px-3.5 py-1.5 text-sm transition-colors"
            :class="topic === t ? 'border-primary bg-primary/10 text-primary' : 'border-border text-muted-foreground hover:bg-muted'"
            @click="topic = t"
          >
            {{ t }}
          </button>
        </div>
      </div>

      <!-- Persona -->
      <p class="mb-2 mt-5 text-sm font-medium">选择 AI 伙伴</p>
      <div class="grid grid-cols-2 gap-3">
        <button
          v-for="p in personas"
          :key="p.id"
          type="button"
          class="flex items-center gap-3 rounded-xl border px-3 py-3 text-left transition-colors"
          :class="persona === p.id ? 'border-primary bg-primary/10' : 'border-border bg-card hover:bg-muted'"
          @click="persona = p.id"
        >
          <img :src="p.img" :alt="p.name" class="h-11 w-11 rounded-full object-cover" />
          <div class="min-w-0">
            <p class="font-medium">{{ p.name }}</p>
            <p class="truncate text-xs text-muted-foreground">{{ p.role }}</p>
          </div>
          <Check v-if="persona === p.id" :size="16" class="ml-auto text-primary" />
        </button>
      </div>

      <!-- Level -->
      <p class="mb-2 mt-5 text-sm font-medium">难度等级</p>
      <div class="grid grid-cols-3 gap-2">
        <button
          v-for="l in levels"
          :key="l.id"
          type="button"
          class="rounded-xl border py-2.5 text-sm font-medium transition-colors"
          :class="level === l.id ? 'border-primary bg-primary/10 text-primary' : 'border-border text-muted-foreground hover:bg-muted'"
          @click="level = l.id"
        >
          {{ l.label }}
        </button>
      </div>

      <button
        type="button"
        class="mt-6 w-full rounded-xl bg-primary py-3 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
        @click="start"
      >
        开始练习
      </button>
    </div>
  </div>
</template>
