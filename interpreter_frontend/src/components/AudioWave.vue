<script setup lang="ts">
defineProps<{ active: boolean }>()

// Fixed bar set with staggered animation delays.
const bars = Array.from({ length: 24 }, (_, i) => i)
</script>

<template>
  <div class="flex h-8 items-center justify-center gap-[3px]" aria-hidden="true">
    <span
      v-for="i in bars"
      :key="i"
      class="w-[3px] rounded-full transition-colors duration-300"
      :class="active ? 'bg-accent' : 'bg-border'"
      :style="
        active
          ? {
              height: '100%',
              transformOrigin: 'center',
              animation: `equalize ${0.7 + (i % 5) * 0.18}s ease-in-out ${
                (i % 7) * 0.07
              }s infinite`,
            }
          : { height: '20%' }
      "
    />
  </div>
</template>
