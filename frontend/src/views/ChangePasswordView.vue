<template>
  <main class="auth-page">
    <section class="auth-card">
      <div class="eyebrow">ACCOUNT SECURITY</div>
      <h1>修改初始密码</h1>
      <p class="muted">密码至少 12 位。修改后需要重新登录。</p>
      <form class="form-stack" @submit.prevent="submit">
        <label>
          当前密码
          <input v-model="currentPassword" type="password" autocomplete="current-password" required />
        </label>
        <label>
          新密码
          <input v-model="newPassword" type="password" autocomplete="new-password" minlength="12" required />
        </label>
        <label>
          再次输入新密码
          <input v-model="confirmation" type="password" autocomplete="new-password" minlength="12" required />
        </label>
        <p v-if="error" class="alert error">{{ error }}</p>
        <button class="button primary wide" :disabled="saving">
          {{ saving ? '正在保存…' : '修改密码并重新登录' }}
        </button>
      </form>
    </section>
  </main>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiClientError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const currentPassword = ref('')
const newPassword = ref('')
const confirmation = ref('')
const error = ref('')
const saving = ref(false)

async function submit() {
  error.value = ''
  if (newPassword.value !== confirmation.value) {
    error.value = '两次输入的新密码不一致'
    return
  }
  saving.value = true
  try {
    await auth.changeInitialPassword(currentPassword.value, newPassword.value)
    await router.replace('/login')
  } catch (reason) {
    error.value = reason instanceof ApiClientError ? reason.message : '修改失败，请稍后重试'
  } finally {
    saving.value = false
  }
}
</script>
