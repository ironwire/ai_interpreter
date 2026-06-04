<script setup lang="ts">
import { ref } from "vue"
import { ChevronDown, Phone } from "lucide-vue-next"

const props = defineProps<{
  modelValue: string
  code: string
  error?: string
}>()
const emit = defineEmits<{
  (e: "update:modelValue", v: string): void
  (e: "update:code", v: string): void
}>()

const codes = [
  { code: "+86", label: "中国 +86", flag: "🇨🇳" },
  { code: "+852", label: "中国香港 +852", flag: "🇭🇰" },
  { code: "+886", label: "中国台湾 +886", flag: "🇹🇼" },
  { code: "+1", label: "美国 +1", flag: "🇺🇸" },
  { code: "+44", label: "英国 +44", flag: "🇬🇧" },
  { code: "+81", label: "日本 +81", flag: "🇯🇵" },
]

const open = ref(false)
function pick(c: string) {
  emit("update:code", c)
  open.value = false
}
</script>

<template>
  <div>
    <div
      class="flex items-stretch overflow-hidden rounded-xl border bg-input transition-colors focus-within:border-primary"
      :class="error ? 'border-danger' : 'border-border'"
    >
      <!-- Country code -->
      <div class="relative">
        <button
          type="button"
          class="flex h-full items-center gap-1.5 border-r border-border px-3 text-sm font-medium text-foreground"
          @click="open = !open"
        >
          <span>{{ props.code }}</span>
          <ChevronDown :size="14" class="text-muted-foreground" />
        </button>
        <ul
          v-if="open"
          class="glass absolute left-0 top-full z-20 mt-1 w-44 overflow-hidden rounded-xl py-1 shadow-xl"
        >
          <li v-for="c in codes" :key="c.code">
            <button
              type="button"
              class="flex w-full items-center gap-2 px-3 py-2 text-left text-sm text-foreground transition-colors hover:bg-primary/15"
              @click="pick(c.code)"
            >
              <span>{{ c.flag }}</span>
              <span>{{ c.label }}</span>
            </button>
          </li>
        </ul>
      </div>
      <!-- Number -->
      <div class="flex flex-1 items-center gap-2 px-3">
        <Phone :size="16" class="text-muted-foreground" />
        <input
          :value="modelValue"
          type="tel"
          inputmode="numeric"
          placeholder="请输入手机号"
          class="w-full bg-transparent py-3 text-sm text-foreground outline-none placeholder:text-muted-foreground"
          @input="emit('update:modelValue', ($event.target as HTMLInputElement).value)"
        />
      </div>
    </div>
    <p v-if="error" class="mt-1.5 text-xs text-danger">{{ error }}</p>
  </div>
</template>
