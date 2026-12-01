<template>
  <main class="auth-page">
    <section class="auth-card">
      <div class="eyebrow">PROJECT BUSINESS CONTROL</div>
      <h1>项目经营管理系统</h1>
      <p class="muted">
        连接项目、合同、收支与部门核算，让每个月的经营结果可以追溯。
      </p>

      <form class="form-stack" @submit.prevent="submit">
        <label>
          用户名
          <input v-model.trim="username" autocomplete="username" required />
        </label>
        <label>
          密码
          <input v-model="password" type="password" autocomplete="current-password" required />
        </label>
        <p v-if="error" class="alert error">{{ error }}</p>
        <button class="button primary wide" :disabled="auth.loading">
          {{ auth.loading ? '正在登录…' : '登录' }}
        </button>
      </form>
    </section>
  </main>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiClientError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const username = ref('')
const password = ref('')
const error = ref('')

async function submit() {
  error.value = ''
  try {
    const user = await auth.login(username.value, password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
    await router.replace(user.mustChangePassword ? '/change-password' : redirect)
  } catch (reason) {
    error.value = reason instanceof ApiClientError ? reason.message : '登录失败，请稍后重试'
  }
}
</script>
