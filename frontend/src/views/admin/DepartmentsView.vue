<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">MASTER DATA</div>
        <h1>部门管理</h1>
        <p class="muted">部门是经营目标、费用、利润和权限隔离的一级维度。</p>
      </div>
    </header>

    <section class="panel">
      <form class="toolbar" @submit.prevent="createDepartment">
        <label>
          部门编码
          <input v-model.trim="newCode" placeholder="例如 RD" maxlength="32" required />
        </label>
        <label>
          部门名称
          <input v-model.trim="newName" placeholder="例如 研发部" maxlength="120" required />
        </label>
        <button class="button primary" type="submit" :disabled="saving">新增部门</button>
      </form>

      <p v-if="error" class="alert error">{{ error }}</p>

      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>编码</th>
              <th>名称</th>
              <th>状态</th>
              <th>更新时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="department in departments" :key="department.id">
              <td><span class="pill">{{ department.code }}</span></td>
              <td>{{ department.name }}</td>
              <td>{{ department.active ? '启用' : '停用' }}</td>
              <td>版本 {{ department.version }}</td>
              <td>
                <button
                  class="button compact ghost-dark"
                  type="button"
                  :disabled="saving"
                  @click="toggle(department)"
                >
                  {{ department.active ? '停用' : '启用' }}
                </button>
              </td>
            </tr>
            <tr v-if="departments.length === 0">
              <td colspan="5" class="muted">尚未创建部门。</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ApiClientError, api } from '@/api/http'
import type { Department } from '@/types'

const departments = ref<Department[]>([])
const newCode = ref('')
const newName = ref('')
const saving = ref(false)
const error = ref('')

onMounted(load)

async function load() {
  try {
    departments.value = await api<Department[]>('/api/departments')
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

async function createDepartment() {
  saving.value = true
  error.value = ''
  try {
    const created = await api<Department>('/api/departments', {
      method: 'POST',
      body: JSON.stringify({ code: newCode.value, name: newName.value })
    })
    departments.value = [...departments.value, created]
      .sort((left, right) => left.code.localeCompare(right.code))
    newCode.value = ''
    newName.value = ''
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function toggle(department: Department) {
  saving.value = true
  error.value = ''
  try {
    const updated = await api<Department>(`/api/departments/${department.id}`, {
      method: 'PUT',
      body: JSON.stringify({
        name: department.name,
        active: !department.active,
        version: department.version
      })
    })
    departments.value = departments.value.map((item) =>
      item.id === updated.id ? updated : item
    )
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
