<script setup lang="ts">
import { ref } from "vue"
import { useRouter } from "vue-router"
import { Eye, EyeOff, Lock, MessageSquareCode } from "lucide-vue-next"
import AuthLayout from "../components/AuthLayout.vue"
import PhoneField from "../components/PhoneField.vue"
import { useToast } from "../composables/useToast"

const router = useRouter()
const { toast, toastError } = useToast()

const phone = ref("")
const code = ref("+86")
const password = ref("")
const showPwd = ref(false)
const remember = ref(true)
const smsMode = ref(false)
const smsCode = ref("")

const errors = ref<{ phone?: string; password?: string }>({})

function validate() {
  errors.value = {}
  if (!/^\d{6,11}$/.test(phone.value)) {
    errors.value.phone = "请输入有效的手机号"
  }
  if (!smsMode.value && password.value.length < 6) {
    errors.value.password = "密码至少 6 位"
  }
  return Object.keys(errors.value).length === 0
}

function submit() {
  if (!validate()) return
  toast("登录成功，欢迎回来")
  setTimeout(() => router.push("/dashboard"), 600)
}

function toggleSms() {
  smsMode.value = !smsMode.value
  errors.value = {}
  if (smsMode.value) toast("验证码已发送")
}
</script>

<template>
  <AuthLayout title="欢迎回来" subtitle="登录 LinguaLink，继续你的语言之旅">
    <form class="flex flex-col gap-4" @submit.prevent="submit">
      <div>
        <label class="mb-1.5 block text-sm font-medium text-foreground">手机号</label>
        <PhoneField
          v-model="phone"
          v-model:code="code"
          :error="errors.phone"
        />
      </div>

      <!-- Password mode -->
      <div v-if="!smsMode">
        <label class="mb-1.5 block text-sm font-medium text-foreground">密码</label>
        <div
          class="flex items-center gap-2 rounded-xl border bg-input px-3 transition-colors focus-within:border-primary"
          :class="errors.password ? 'border-danger' : 'border-border'"
        >
          <Lock :size="16" class="text-muted-foreground" />
          <input
            v-model="password"
            :type="showPwd ? 'text' : 'password'"
            placeholder="请输入密码"
            class="w-full bg-transparent py-3 text-sm text-foreground outline-none placeholder:text-muted-foreground"
          />
          <button type="button" class="text-muted-foreground hover:text-foreground" @click="showPwd = !showPwd">
            <component :is="showPwd ? EyeOff : Eye" :size="16" />
          </button>
        </div>
        <p v-if="errors.password" class="mt-1.5 text-xs text-danger">{{ errors.password }}</p>
      </div>

      <!-- SMS mode -->
      <div v-else>
        <label class="mb-1.5 block text-sm font-medium text-foreground">短信验证码</label>
        <input
          v-model="smsCode"
          inputmode="numeric"
          placeholder="请输入 6 位验证码"
          class="w-full rounded-xl border border-border bg-input px-3 py-3 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-primary"
        />
      </div>

      <div class="flex items-center justify-between text-sm">
        <label class="flex cursor-pointer items-center gap-2 text-muted-foreground">
          <input
            v-model="remember"
            type="checkbox"
            class="h-4 w-4 rounded border-border accent-[var(--primary)]"
          />
          记住我
        </label>
        <button type="button" class="text-primary hover:underline" @click="toastError('请联系管理员重置密码')">
          忘记密码？
        </button>
      </div>

      <button
        type="submit"
        class="mt-1 w-full rounded-xl bg-primary py-3 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
      >
        登录
      </button>

      <div class="flex items-center gap-3 py-1">
        <span class="h-px flex-1 bg-border"></span>
        <span class="text-xs text-muted-foreground">或</span>
        <span class="h-px flex-1 bg-border"></span>
      </div>

      <button
        type="button"
        class="flex w-full items-center justify-center gap-2 rounded-xl border border-border bg-card py-3 text-sm font-medium text-foreground transition-colors hover:bg-muted"
        @click="toggleSms"
      >
        <MessageSquareCode :size="16" />
        {{ smsMode ? "使用密码登录" : "使用短信验证码登录" }}
      </button>
    </form>

    <template #footer>
      <p class="text-center text-sm text-muted-foreground">
        还没有账号？
        <RouterLink to="/register" class="font-medium text-primary hover:underline">立即注册</RouterLink>
      </p>
    </template>
  </AuthLayout>
</template>
