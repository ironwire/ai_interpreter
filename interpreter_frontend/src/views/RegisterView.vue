<script setup lang="ts">
import { computed, onUnmounted, ref } from "vue"
import { useRouter } from "vue-router"
import {
  Eye,
  EyeOff,
  Lock,
  User,
  Check,
  Mic,
  MessagesSquare,
  Briefcase,
  Globe,
} from "lucide-vue-next"
import AuthLayout from "../components/AuthLayout.vue"
import PhoneField from "../components/PhoneField.vue"
import OtpInput from "../components/OtpInput.vue"
import { useToast } from "../composables/useToast"

const router = useRouter()
const { toast, toastError } = useToast()

const step = ref(1)

// Step 1
const phone = ref("")
const code = ref("+86")
const otp = ref("")
const countdown = ref(0)
let timer: ReturnType<typeof setInterval> | null = null

function sendCode() {
  if (!/^\d{6,11}$/.test(phone.value)) {
    toastError("请输入有效的手机号")
    return
  }
  if (countdown.value > 0) return
  toast("验证码已发送")
  countdown.value = 59
  timer = setInterval(() => {
    countdown.value--
    if (countdown.value <= 0 && timer) clearInterval(timer)
  }, 1000)
}

function verify() {
  if (otp.value.length !== 6) {
    toastError("请输入完整的 6 位验证码")
    return
  }
  step.value = 2
}

// Step 2
const password = ref("")
const confirm = ref("")
const showPwd = ref(false)

const rules = computed(() => ({
  length: password.value.length >= 8,
  upper: /[A-Z]/.test(password.value),
  number: /\d/.test(password.value),
}))
const strength = computed(() => {
  const score = Object.values(rules.value).filter(Boolean).length
  return score
})
const strengthLabel = computed(() => ["太弱", "较弱", "中等", "强"][strength.value] ?? "太弱")
const strengthColor = computed(
  () => ["bg-danger", "bg-danger", "bg-amber-400", "bg-success"][strength.value] ?? "bg-danger",
)

function continueStep2() {
  if (strength.value < 3) {
    toastError("密码需满足全部要求")
    return
  }
  if (password.value !== confirm.value) {
    toastError("两次输入的密码不一致")
    return
  }
  step.value = 3
}

// Step 3
const nickname = ref("")
const useCase = ref("interpret")
const nativeLang = ref("中文")
const targetLang = ref("English")

const useCases = [
  { id: "interpret", icon: Mic, label: "实时传译" },
  { id: "speaking", icon: MessagesSquare, label: "英语口语练习" },
  { id: "business", icon: Briefcase, label: "商务英语" },
]

function finish() {
  if (!nickname.value.trim()) {
    toastError("请填写昵称")
    return
  }
  toast("注册成功，欢迎加入 LinguaLink")
  setTimeout(() => router.push("/dashboard"), 600)
}

onUnmounted(() => {
  if (timer) clearInterval(timer)
})

const subtitle = computed(
  () =>
    ({ 1: "验证你的手机号", 2: "设置一个安全的密码", 3: "完善个人资料" })[step.value],
)
</script>

<template>
  <AuthLayout title="创建账号" :subtitle="subtitle">
    <!-- Progress -->
    <div class="mb-7 flex items-center justify-center gap-2">
      <template v-for="s in 3" :key="s">
        <div
          class="flex h-8 w-8 items-center justify-center rounded-full text-sm font-semibold transition-colors"
          :class="
            s < step
              ? 'bg-accent text-accent-foreground'
              : s === step
                ? 'bg-primary text-primary-foreground'
                : 'bg-muted text-muted-foreground'
          "
        >
          <Check v-if="s < step" :size="16" />
          <span v-else>{{ s }}</span>
        </div>
        <span v-if="s < 3" class="h-0.5 w-8 rounded" :class="s < step ? 'bg-accent' : 'bg-muted'"></span>
      </template>
    </div>

    <!-- Step 1: Phone verification -->
    <div v-if="step === 1" class="flex flex-col gap-4">
      <div>
        <label class="mb-1.5 block text-sm font-medium">手机号</label>
        <PhoneField v-model="phone" v-model:code="code" />
      </div>
      <button
        type="button"
        class="w-full rounded-xl border border-border bg-card py-3 text-sm font-medium text-foreground transition-colors hover:bg-muted disabled:opacity-60"
        :disabled="countdown > 0"
        @click="sendCode"
      >
        {{ countdown > 0 ? `重新发送 (${countdown}s)` : "发送验证码" }}
      </button>
      <div>
        <label class="mb-1.5 block text-sm font-medium">验证码</label>
        <OtpInput v-model="otp" />
      </div>
      <button
        type="button"
        class="mt-1 w-full rounded-xl bg-primary py-3 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
        @click="verify"
      >
        验证并继续
      </button>
    </div>

    <!-- Step 2: Password -->
    <div v-else-if="step === 2" class="flex flex-col gap-4">
      <div>
        <label class="mb-1.5 block text-sm font-medium">设置密码</label>
        <div class="flex items-center gap-2 rounded-xl border border-border bg-input px-3 transition-colors focus-within:border-primary">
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
        <!-- Strength bar -->
        <div v-if="password" class="mt-2 flex items-center gap-2">
          <div class="h-1.5 flex-1 overflow-hidden rounded-full bg-muted">
            <div
              class="h-full rounded-full transition-all"
              :class="strengthColor"
              :style="{ width: `${(strength / 3) * 100}%` }"
            ></div>
          </div>
          <span class="text-xs text-muted-foreground">{{ strengthLabel }}</span>
        </div>
      </div>

      <div>
        <label class="mb-1.5 block text-sm font-medium">确认密码</label>
        <div class="flex items-center gap-2 rounded-xl border border-border bg-input px-3 transition-colors focus-within:border-primary">
          <Lock :size="16" class="text-muted-foreground" />
          <input
            v-model="confirm"
            :type="showPwd ? 'text' : 'password'"
            placeholder="请再次输入密码"
            class="w-full bg-transparent py-3 text-sm text-foreground outline-none placeholder:text-muted-foreground"
          />
        </div>
      </div>

      <ul class="flex flex-col gap-1.5 rounded-xl bg-muted/50 p-3 text-xs">
        <li class="flex items-center gap-2" :class="rules.length ? 'text-success' : 'text-muted-foreground'">
          <Check :size="14" /> 至少 8 个字符
        </li>
        <li class="flex items-center gap-2" :class="rules.upper ? 'text-success' : 'text-muted-foreground'">
          <Check :size="14" /> 包含大写字母
        </li>
        <li class="flex items-center gap-2" :class="rules.number ? 'text-success' : 'text-muted-foreground'">
          <Check :size="14" /> 包含数字
        </li>
      </ul>

      <div class="flex gap-3">
        <button
          type="button"
          class="flex-1 rounded-xl border border-border bg-card py-3 text-sm font-medium text-foreground transition-colors hover:bg-muted"
          @click="step = 1"
        >
          上一步
        </button>
        <button
          type="button"
          class="flex-1 rounded-xl bg-primary py-3 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
          @click="continueStep2"
        >
          继续
        </button>
      </div>
    </div>

    <!-- Step 3: Profile -->
    <div v-else class="flex flex-col gap-4">
      <div>
        <label class="mb-1.5 block text-sm font-medium">昵称</label>
        <div class="flex items-center gap-2 rounded-xl border border-border bg-input px-3 transition-colors focus-within:border-primary">
          <User :size="16" class="text-muted-foreground" />
          <input
            v-model="nickname"
            placeholder="给自己起个名字"
            class="w-full bg-transparent py-3 text-sm text-foreground outline-none placeholder:text-muted-foreground"
          />
        </div>
      </div>

      <div>
        <label class="mb-2 block text-sm font-medium">主要用途</label>
        <div class="flex flex-col gap-2">
          <button
            v-for="u in useCases"
            :key="u.id"
            type="button"
            class="flex items-center gap-3 rounded-xl border px-4 py-3 text-left transition-colors"
            :class="
              useCase === u.id
                ? 'border-primary bg-primary/10'
                : 'border-border bg-card hover:bg-muted'
            "
            @click="useCase = u.id"
          >
            <div
              class="flex h-9 w-9 items-center justify-center rounded-lg"
              :class="useCase === u.id ? 'bg-primary text-primary-foreground' : 'bg-muted text-muted-foreground'"
            >
              <component :is="u.icon" :size="18" />
            </div>
            <span class="text-sm font-medium">{{ u.label }}</span>
            <Check v-if="useCase === u.id" :size="18" class="ml-auto text-primary" />
          </button>
        </div>
      </div>

      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="mb-1.5 block text-sm font-medium">母语</label>
          <div class="flex items-center gap-2 rounded-xl border border-border bg-input px-3">
            <Globe :size="16" class="text-muted-foreground" />
            <select v-model="nativeLang" class="w-full bg-transparent py-3 text-sm text-foreground outline-none">
              <option>中文</option>
              <option>English</option>
              <option>日本語</option>
            </select>
          </div>
        </div>
        <div>
          <label class="mb-1.5 block text-sm font-medium">目标语言</label>
          <div class="flex items-center gap-2 rounded-xl border border-border bg-input px-3">
            <Globe :size="16" class="text-muted-foreground" />
            <select v-model="targetLang" class="w-full bg-transparent py-3 text-sm text-foreground outline-none">
              <option>English</option>
              <option>中文</option>
              <option>日本語</option>
            </select>
          </div>
        </div>
      </div>

      <div class="flex gap-3">
        <button
          type="button"
          class="flex-1 rounded-xl border border-border bg-card py-3 text-sm font-medium text-foreground transition-colors hover:bg-muted"
          @click="step = 2"
        >
          上一步
        </button>
        <button
          type="button"
          class="flex-1 rounded-xl bg-primary py-3 text-sm font-semibold text-primary-foreground shadow-lg shadow-primary/30 transition-transform hover:-translate-y-0.5"
          @click="finish"
        >
          开始使用
        </button>
      </div>
    </div>

    <template #footer>
      <p class="text-center text-sm text-muted-foreground">
        已有账号？
        <RouterLink to="/login" class="font-medium text-primary hover:underline">立即登录</RouterLink>
      </p>
    </template>
  </AuthLayout>
</template>
