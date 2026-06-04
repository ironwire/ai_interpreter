<script setup lang="ts">
import { Languages, LogOut, Settings, Timer, Wifi } from "lucide-vue-next"
import ThemeToggle from "./ThemeToggle.vue"

withDefaults(
  defineProps<{
    connected?: boolean
    elapsed?: string
    endable?: boolean
    title?: string
    subtitle?: string
  }>(),
  {
    title: "LinguaLink",
    subtitle: "AI 传译 · 语言陪练",
    endable: true,
  },
)

defineEmits<{
  (e: "open-settings"): void
  (e: "end-session"): void
}>()
</script>

<template>
  <header
    class="sticky top-0 z-30 flex items-center justify-between border-b border-border bg-card/80 px-4 py-3 backdrop-blur-md sm:px-6"
  >
    <div class="flex items-center gap-3">
      <div
        class="flex h-10 w-10 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-sm"
      >
        <Languages :size="22" :stroke-width="2.25" />
      </div>
      <div class="leading-tight">
        <h1 class="text-base font-semibold tracking-tight sm:text-lg">
          {{ title }}
        </h1>
        <p class="text-xs text-muted-foreground">{{ subtitle }}</p>
      </div>
    </div>

    <div class="flex items-center gap-2 sm:gap-3">
      <div
        v-if="elapsed"
        class="hidden items-center gap-1.5 rounded-full border border-border bg-muted px-3 py-1.5 text-xs font-medium text-muted-foreground sm:flex"
      >
        <Timer :size="14" class="text-primary" />
        <span class="tabular-nums">{{ elapsed }}</span>
      </div>
      <div
        v-if="connected !== undefined"
        class="hidden items-center gap-1.5 rounded-full border border-border bg-muted px-3 py-1.5 text-xs font-medium text-muted-foreground sm:flex"
      >
        <Wifi
          :size="14"
          :class="connected ? 'text-success' : 'text-danger'"
        />
        <span>{{ connected ? "已连接云端" : "未连接" }}</span>
      </div>
      <ThemeToggle />
      <button
        type="button"
        class="flex h-10 w-10 items-center justify-center rounded-xl border border-border bg-card text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
        aria-label="设置"
        @click="$emit('open-settings')"
      >
        <Settings :size="20" />
      </button>
      <button
        v-if="endable && elapsed"
        type="button"
        class="hidden items-center gap-1.5 rounded-xl border border-border bg-card px-3 py-2 text-xs font-medium text-muted-foreground transition-colors hover:bg-danger/10 hover:text-danger sm:flex"
        @click="$emit('end-session')"
      >
        <LogOut :size="14" />
        <span>结束会话</span>
      </button>
    </div>
  </header>
</template>
