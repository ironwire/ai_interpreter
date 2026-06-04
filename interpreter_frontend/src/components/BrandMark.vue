<script setup lang="ts">
import { Languages } from "lucide-vue-next"

withDefaults(defineProps<{ size?: "sm" | "md" }>(), { size: "md" })
</script>

<template>
  <RouterLink to="/" class="flex items-center gap-2.5">
    <div
      class="flex items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-lg shadow-primary/30"
      :class="size === 'sm' ? 'h-8 w-8' : 'h-10 w-10'"
    >
      <Languages :size="size === 'sm' ? 18 : 22" :stroke-width="2.25" />
    </div>
    <span
      class="font-semibold tracking-tight"
      :class="size === 'sm' ? 'text-base' : 'text-lg'"
    >
      LinguaLink
    </span>
  </RouterLink>
</template>
