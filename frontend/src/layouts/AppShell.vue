<template>
  <div class="app-shell">
    <aside class="sidebar">
      <RouterLink class="brand" to="/dashboard" aria-label="经营管理系统首页">
        <span class="brand-mark">经</span>
        <span>经营管理系统</span>
      </RouterLink>

      <nav class="navigation" aria-label="主导航">
        <template v-for="item in items" :key="item.name">
          <RouterLink
            v-if="item.enabled"
            :to="item.to"
            class="nav-item"
            active-class="active"
          >
            {{ item.label }}
          </RouterLink>
          <span v-else class="nav-item disabled" :title="`${item.label}：尚未实施`">
            {{ item.label }}
            <small>待实施</small>
          </span>
        </template>
      </nav>

      <div class="account">
        <div class="account-name">{{ auth.user?.displayName }}</div>
        <div class="account-meta">
          {{ roleSummary }}
        </div>
        <button class="button ghost compact" type="button" @click="logout">
          退出登录
        </button>
      </div>
    </aside>

    <main class="content">
      <RouterView />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { navigationFor } from '@/auth/navigation'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const items = computed(() => navigationFor(auth.user))

const roleSummary = computed(() => {
  if (auth.isSystemAdmin) {
    return '系统管理员'
  }
  if (auth.isBusinessAdmin) {
    return '经营管理员'
  }
  return auth.user?.businessRoles.length ? '经营业务用户' : '未分配业务权限'
})

async function logout() {
  await auth.logout()
  await router.push('/login')
}
</script>
