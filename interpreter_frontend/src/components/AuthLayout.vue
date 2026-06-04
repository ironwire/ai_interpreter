<script setup lang="ts">
import BrandMark from "./BrandMark.vue"
import ThemeToggle from "./ThemeToggle.vue"

defineProps<{ title: string; subtitle?: string }>()
</script>

<template>
  <div class="flex min-h-screen flex-col bg-background bg-gradient-app">
    <header class="flex items-center justify-between px-4 py-4 sm:px-6">
      <BrandMark size="sm" />
      <ThemeToggle />
    </header>

    <main class="flex flex-1 items-center justify-center px-4 py-8">
      <div class="w-full max-w-md">
        <div class="mb-6 text-center">
          <h1 class="text-2xl font-bold tracking-tight">{{ title }}</h1>
          <p v-if="subtitle" class="mt-1.5 text-sm text-muted-foreground">{{ subtitle }}</p>
        </div>
        <div class="glass rounded-2xl p-6 shadow-xl sm:p-8">
          <slot />
        </div>
        <div class="mt-6">
          <slot name="footer" />
        </div>
      </div>
    </main>
  </div>
</template>
