<script setup lang="ts">
import { Moon, Sun } from "lucide-vue-next"
import { useTheme } from "../composables/useTheme"

const { theme, toggleTheme } = useTheme()
</script>

<template>
  <button
    type="button"
    class="flex h-10 w-10 items-center justify-center rounded-xl border border-border bg-card text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
    :aria-label="theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'"
    @click="toggleTheme"
  >
    <Sun v-if="theme === 'dark'" :size="18" />
    <Moon v-else :size="18" />
  </button>
</template>
