import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { ApiClientError, api, ensureCsrf, resetCsrfToken } from '@/api/http'
import type { CurrentUser } from '@/types'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<CurrentUser | null>(null)
  const initialized = ref(false)
  const loading = ref(false)

  const isAuthenticated = computed(() => user.value !== null)
  const isSystemAdmin = computed(() => user.value?.systemAdmin === true)
  const isBusinessAdmin = computed(() =>
    user.value?.businessRoles.some((role) => role.role === 'BUSINESS_ADMIN') === true
  )
  const hasBusinessAccess = computed(() =>
    (user.value?.businessRoles.length ?? 0) > 0
  )

  async function initialize(force = false) {
    if (initialized.value && !force) {
      return
    }
    try {
      user.value = await api<CurrentUser>('/api/auth/me')
    } catch (error) {
      if (!(error instanceof ApiClientError) || error.status !== 401) {
        throw error
      }
      user.value = null
    } finally {
      initialized.value = true
    }
  }

  async function login(username: string, password: string) {
    loading.value = true
    try {
      await ensureCsrf(true)
      user.value = await api<CurrentUser>('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password })
      })
      resetCsrfToken()
      await ensureCsrf(true)
      initialized.value = true
      return user.value
    } finally {
      loading.value = false
    }
  }

  async function logout() {
    try {
      await api<void>('/api/auth/logout', { method: 'POST' })
    } finally {
      user.value = null
      resetCsrfToken()
    }
  }

  async function changeInitialPassword(currentPassword: string, newPassword: string) {
    await api<void>('/api/auth/password', {
      method: 'PUT',
      body: JSON.stringify({ currentPassword, newPassword })
    })
    user.value = null
    initialized.value = true
    resetCsrfToken()
  }

  return {
    user,
    initialized,
    loading,
    isAuthenticated,
    isSystemAdmin,
    isBusinessAdmin,
    hasBusinessAccess,
    initialize,
    login,
    logout,
    changeInitialPassword
  }
})
