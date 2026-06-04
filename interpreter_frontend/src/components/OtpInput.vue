<script setup lang="ts">
import { ref } from "vue"

const props = defineProps<{ modelValue: string; length?: number }>()
const emit = defineEmits<{ (e: "update:modelValue", v: string): void }>()

const len = props.length ?? 6
const inputs = ref<HTMLInputElement[]>([])

function digits(): string[] {
  return Array.from({ length: len }, (_, i) => props.modelValue[i] ?? "")
}

function setEl(el: any, i: number) {
  if (el) inputs.value[i] = el as HTMLInputElement
}

function onInput(e: Event, i: number) {
  const target = e.target as HTMLInputElement
  const val = target.value.replace(/\D/g, "")
  const arr = digits()
  if (val.length > 1) {
    // paste handling
    const chars = val.slice(0, len).split("")
    for (let j = 0; j < chars.length && i + j < len; j++) {
      arr[i + j] = chars[j]
    }
    emit("update:modelValue", arr.join(""))
    const next = Math.min(i + chars.length, len - 1)
    inputs.value[next]?.focus()
    return
  }
  arr[i] = val
  emit("update:modelValue", arr.join(""))
  if (val && i < len - 1) inputs.value[i + 1]?.focus()
}

function onKeydown(e: KeyboardEvent, i: number) {
  if (e.key === "Backspace" && !digits()[i] && i > 0) {
    inputs.value[i - 1]?.focus()
  }
}
</script>

<template>
  <div class="flex justify-between gap-2">
    <input
      v-for="(d, i) in digits()"
      :key="i"
      :ref="(el) => setEl(el, i)"
      :value="d"
      inputmode="numeric"
      maxlength="1"
      class="h-14 w-full rounded-xl border border-border bg-input text-center text-xl font-semibold text-foreground outline-none transition-colors focus:border-primary"
      @input="onInput($event, i)"
      @keydown="onKeydown($event, i)"
    />
  </div>
</template>
