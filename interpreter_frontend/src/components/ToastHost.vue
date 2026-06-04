<script setup lang="ts">
import { CheckCircle2, XCircle, Info } from "lucide-vue-next"
import { useToast } from "../composables/useToast"

const { toasts } = useToast()
</script>

<template>
  <div
    class="pointer-events-none fixed inset-x-0 top-4 z-[100] flex flex-col items-center gap-2 px-4"
  >
    <TransitionGroup name="toast">
      <div
        v-for="t in toasts"
        :key="t.id"
        class="glass pointer-events-auto flex items-center gap-2 rounded-full px-4 py-2.5 text-sm font-medium text-foreground shadow-lg"
      >
        <CheckCircle2 v-if="t.kind === 'success'" :size="16" class="text-success" />
        <XCircle v-else-if="t.kind === 'error'" :size="16" class="text-danger" />
        <Info v-else :size="16" class="text-primary" />
        {{ t.message }}
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-enter-active,
.toast-leave-active {
  transition: all 0.25s ease;
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}
</style>
