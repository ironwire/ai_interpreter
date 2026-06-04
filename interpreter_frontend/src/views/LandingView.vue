<script setup lang="ts">
import { useRouter } from "vue-router"
import { Mic, MessagesSquare, Sparkles, ArrowRight, Menu } from "lucide-vue-next"
import { ref } from "vue"
import BrandMark from "../components/BrandMark.vue"
import ThemeToggle from "../components/ThemeToggle.vue"

const router = useRouter()
const mobileOpen = ref(false)

const features = [
  {
    icon: Mic,
    title: "实时传译",
    desc: "说中文，即时获得地道英文表达，专为商务会议与跨语言沟通打造。",
    tag: "中文 → 英文",
  },
  {
    icon: MessagesSquare,
    title: "AI 口语陪练",
    desc: "随时随地与你的专属 AI 伙伴自由对话，在真实语境中练就一口流利英语。",
    tag: "智能对话",
  },
  {
    icon: Sparkles,
    title: "个性化反馈",
    desc: "每次发言后给出更自然的表达建议与语法点评，让进步看得见。",
    tag: "智能纠错",
  },
]
</script>

<template>
  <div class="min-h-screen bg-background bg-gradient-app">
    <!-- Nav -->
    <header class="sticky top-0 z-40 border-b border-border/60 bg-background/70 backdrop-blur-md">
      <nav class="mx-auto flex max-w-6xl items-center justify-between px-4 py-3.5 sm:px-6">
        <BrandMark />
        <div class="hidden items-center gap-7 md:flex">
          <a href="#features" class="text-sm text-muted-foreground transition-colors hover:text-foreground">功能</a>
          <a href="#pricing" class="text-sm text-muted-foreground transition-colors hover:text-foreground">定价</a>
          <ThemeToggle />
          <RouterLink to="/login" class="text-sm font-medium text-foreground transition-colors hover:text-primary">登录</RouterLink>
          <RouterLink
            to="/register"
            class="rounded-xl bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
          >
            注册
          </RouterLink>
        </div>
        <div class="flex items-center gap-2 md:hidden">
          <ThemeToggle />
          <button
            class="flex h-10 w-10 items-center justify-center rounded-xl border border-border bg-card text-foreground"
            aria-label="菜单"
            @click="mobileOpen = !mobileOpen"
          >
            <Menu :size="20" />
          </button>
        </div>
      </nav>
      <div v-if="mobileOpen" class="border-t border-border/60 px-4 py-3 md:hidden">
        <div class="flex flex-col gap-1">
          <a href="#features" class="rounded-lg px-3 py-2 text-sm text-muted-foreground hover:bg-muted" @click="mobileOpen = false">功能</a>
          <a href="#pricing" class="rounded-lg px-3 py-2 text-sm text-muted-foreground hover:bg-muted" @click="mobileOpen = false">定价</a>
          <RouterLink to="/login" class="rounded-lg px-3 py-2 text-sm text-foreground hover:bg-muted">登录</RouterLink>
          <RouterLink to="/register" class="rounded-lg bg-primary px-3 py-2 text-center text-sm font-semibold text-primary-foreground">注册</RouterLink>
        </div>
      </div>
    </header>

    <!-- Hero -->
    <section class="mx-auto grid max-w-6xl items-center gap-10 px-4 py-16 sm:px-6 lg:grid-cols-2 lg:py-24">
      <div class="text-center lg:text-left">
        <span
          class="glass inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-xs font-medium text-accent"
        >
          <Sparkles :size="14" />
          AI 驱动的语言伙伴
        </span>
        <h1 class="mt-5 text-balance text-4xl font-bold leading-tight tracking-tight sm:text-5xl lg:text-6xl">
          打破语言壁垒，<br class="hidden sm:block" />
          <span class="bg-gradient-to-r from-primary to-accent bg-clip-text text-transparent">从每一次对话开始</span>
        </h1>
        <p class="mx-auto mt-5 max-w-xl text-pretty text-base leading-relaxed text-muted-foreground lg:mx-0 sm:text-lg">
          LinguaLink 集实时中英传译与 AI 口语陪练于一体，为中国职场人与年轻学习者带来流畅、自然的跨语言沟通体验。
        </p>
        <div class="mt-8 flex flex-col items-center gap-3 sm:flex-row lg:items-start lg:justify-start">
          <button
            class="group inline-flex w-full items-center justify-center gap-2 rounded-xl bg-primary px-6 py-3.5 text-base font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5 sm:w-auto"
            @click="router.push('/interpret')"
          >
            <Mic :size="18" />
            开始传译
            <ArrowRight :size="18" class="transition-transform group-hover:translate-x-1" />
          </button>
          <button
            class="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-border bg-card px-6 py-3.5 text-base font-semibold text-foreground transition-colors hover:bg-muted sm:w-auto"
            @click="router.push('/practice')"
          >
            <MessagesSquare :size="18" />
            练习口语
          </button>
        </div>
      </div>

      <div class="relative">
        <div class="absolute inset-0 -z-10 rounded-[2rem] bg-primary/20 blur-3xl"></div>
        <img
          src="/hero.png"
          alt="实时语言传译示意图"
          class="animate-float-slow w-full rounded-[2rem] border border-border/60 shadow-2xl"
        />
      </div>
    </section>

    <!-- Features -->
    <section id="features" class="mx-auto max-w-6xl px-4 pb-20 sm:px-6">
      <div class="mb-10 text-center">
        <h2 class="text-balance text-3xl font-bold tracking-tight sm:text-4xl">一个应用，三大核心能力</h2>
        <p class="mx-auto mt-3 max-w-2xl text-pretty text-muted-foreground">无论是正式会议还是日常练习，LinguaLink 都能成为你最得力的语言助手。</p>
      </div>
      <div class="grid gap-5 md:grid-cols-3">
        <article
          v-for="f in features"
          :key="f.title"
          class="glass group rounded-2xl p-6 transition-transform hover:-translate-y-1"
        >
          <div class="flex h-12 w-12 items-center justify-center rounded-xl bg-primary/15 text-primary">
            <component :is="f.icon" :size="24" />
          </div>
          <span class="mt-5 inline-block rounded-full bg-accent/15 px-2.5 py-1 text-xs font-medium text-accent">{{ f.tag }}</span>
          <h3 class="mt-3 text-lg font-semibold">{{ f.title }}</h3>
          <p class="mt-2 text-sm leading-relaxed text-muted-foreground">{{ f.desc }}</p>
        </article>
      </div>
    </section>

    <!-- Footer -->
    <footer id="pricing" class="border-t border-border/60">
      <div class="mx-auto flex max-w-6xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-muted-foreground sm:flex-row sm:px-6">
        <BrandMark size="sm" />
        <p>© 2026 LinguaLink. 让世界听懂彼此。</p>
      </div>
    </footer>
  </div>
</template>
