<script setup lang="ts">
import { useRouter } from "vue-router"
import { AudioLines, Sparkles, ArrowRight, Clock, FileText, MessagesSquare } from "lucide-vue-next"
import BrandMark from "../components/BrandMark.vue"
import ThemeToggle from "../components/ThemeToggle.vue"

const router = useRouter()

const recent = [
  { title: "季度业务回顾会议", time: "今天 14:32", duration: "28 分钟", snippet: "感谢大家今天抽出时间参加这次季度业务回顾…" },
  { title: "供应商合同沟通", time: "昨天 10:15", duration: "12 分钟", snippet: "我们需要在下周之前敲定供应商合同的最终条款…" },
  { title: "亚太市场拓展讨论", time: "周一 16:40", duration: "45 分钟", snippet: "接下来我想重点谈谈亚太市场的拓展计划…" },
]
</script>

<template>
  <div class="min-h-screen bg-background bg-gradient-app">
    <header class="sticky top-0 z-40 border-b border-border/60 bg-background/70 backdrop-blur-md">
      <div class="mx-auto flex max-w-5xl items-center justify-between px-4 py-3.5 sm:px-6">
        <BrandMark size="sm" />
        <div class="flex items-center gap-3">
          <ThemeToggle />
          <div class="flex h-9 w-9 items-center justify-center rounded-full bg-primary/15 text-sm font-semibold text-primary">
            林
          </div>
        </div>
      </div>
    </header>

    <main class="mx-auto max-w-5xl px-4 py-8 sm:px-6">
      <div class="mb-7">
        <h1 class="text-2xl font-bold tracking-tight sm:text-3xl">你好，欢迎回来 👋</h1>
        <p class="mt-1.5 text-muted-foreground">选择一个模式，开始今天的语言练习吧。</p>
      </div>

      <!-- Feature cards -->
      <div class="grid gap-5 md:grid-cols-2">
        <!-- Card A: Interpretation -->
        <article class="glass group relative overflow-hidden rounded-2xl p-6">
          <div class="absolute -right-8 -top-8 h-32 w-32 rounded-full bg-primary/20 blur-2xl"></div>
          <div class="relative">
            <div class="flex h-12 w-12 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-lg shadow-primary/30">
              <AudioLines :size="24" />
            </div>
            <h2 class="mt-5 text-xl font-semibold">实时传译</h2>
            <p class="mt-1.5 text-sm leading-relaxed text-muted-foreground">说中文，即时获得英文译文，适用于会议与跨语言交流。</p>
            <button
              class="mt-6 inline-flex items-center gap-2 rounded-xl bg-primary px-5 py-2.5 text-sm font-semibold text-primary-foreground transition-transform hover:-translate-y-0.5"
              @click="router.push('/interpret')"
            >
              开始会话
              <ArrowRight :size="16" class="transition-transform group-hover:translate-x-1" />
            </button>
          </div>
        </article>

        <!-- Card B: Speaking practice (coming soon) -->
        <article class="glass group relative overflow-hidden rounded-2xl p-6">
          <span class="absolute right-4 top-4 rounded-full bg-accent/15 px-2.5 py-1 text-xs font-medium text-accent">敬请期待</span>
          <div class="flex h-12 w-12 items-center justify-center rounded-xl bg-accent/20 text-accent">
            <Sparkles :size="24" />
          </div>
          <h2 class="mt-5 text-xl font-semibold">AI 口语陪练</h2>
          <p class="mt-1.5 text-sm leading-relaxed text-muted-foreground">与你的专属 AI 伙伴练习英语口语，在对话中自然提升。</p>
          <button
            class="mt-6 inline-flex items-center gap-2 rounded-xl border border-border bg-card px-5 py-2.5 text-sm font-semibold text-foreground transition-colors hover:bg-muted"
            @click="router.push('/practice')"
          >
            <MessagesSquare :size="16" />
            抢先体验
          </button>
        </article>
      </div>

      <!-- Recent sessions -->
      <section class="mt-10">
        <h3 class="mb-4 text-lg font-semibold">最近的会话</h3>
        <div class="glass divide-y divide-border/60 overflow-hidden rounded-2xl">
          <div
            v-for="r in recent"
            :key="r.title"
            class="flex items-center gap-4 px-5 py-4 transition-colors hover:bg-muted/40"
          >
            <div class="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-primary/15 text-primary">
              <FileText :size="18" />
            </div>
            <div class="min-w-0 flex-1">
              <p class="truncate font-medium">{{ r.title }}</p>
              <p class="truncate text-sm text-muted-foreground">{{ r.snippet }}</p>
            </div>
            <div class="hidden shrink-0 flex-col items-end text-xs text-muted-foreground sm:flex">
              <span>{{ r.time }}</span>
              <span class="mt-1 inline-flex items-center gap-1">
                <Clock :size="12" />
                {{ r.duration }}
              </span>
            </div>
          </div>
        </div>
      </section>
    </main>
  </div>
</template>
