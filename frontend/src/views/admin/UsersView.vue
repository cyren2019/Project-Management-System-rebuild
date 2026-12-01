<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">IDENTITY & ACCESS</div>
        <h1>用户与权限</h1>
        <p class="muted">
          系统管理权限与经营业务权限分离。账号必须显式获得部门角色后才能处理经营数据。
        </p>
      </div>
    </header>

    <section class="panel">
      <h2>新建账号</h2>
      <form class="toolbar" @submit.prevent="createUser">
        <label>
          用户名
          <input v-model.trim="createForm.username" minlength="3" maxlength="80" required />
        </label>
        <label>
          姓名
          <input v-model.trim="createForm.displayName" maxlength="120" required />
        </label>
        <label>
          初始密码
          <input v-model="createForm.initialPassword" type="password" minlength="12" required />
        </label>
        <label class="checkbox-label">
          <input v-model="createForm.systemAdmin" type="checkbox" />
          系统管理员
        </label>
        <button class="button primary" type="submit" :disabled="saving">创建账号</button>
      </form>
      <p v-if="error" class="alert error">{{ error }}</p>
    </section>

    <section class="panel">
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>账号</th>
              <th>姓名</th>
              <th>类型</th>
              <th>部门</th>
              <th>业务角色</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in users" :key="item.id">
              <td>{{ item.username }}</td>
              <td>{{ item.displayName }}</td>
              <td>{{ item.systemAdmin ? '系统管理员' : '普通用户' }}</td>
              <td>{{ departmentSummary(item) }}</td>
              <td>{{ roleSummary(item) }}</td>
              <td>{{ item.mustChangePassword ? '待改密' : '正常' }}</td>
              <td>
                <button class="button compact ghost-dark" type="button" @click="edit(item)">
                  配置权限
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <form v-if="editing" class="drawer" @submit.prevent="saveAccess">
        <div class="section-heading">
          <div>
            <h2>{{ editing.displayName }} 的权限</h2>
            <p class="muted">每个有部门成员关系的用户必须指定一个主部门。</p>
          </div>
          <button class="button ghost-dark compact" type="button" @click="editing = null">
            关闭
          </button>
        </div>

        <div class="toolbar">
          <label class="checkbox-label">
            <input v-model="editSystemAdmin" type="checkbox" />
            系统管理员
          </label>
          <label class="checkbox-label">
            <input v-model="businessAdmin" type="checkbox" />
            经营管理员（全部部门）
          </label>
          <label class="checkbox-label">
            <input v-model="globalViewer" type="checkbox" />
            公司全局只读
          </label>
        </div>

        <h3>部门与职责</h3>
        <div v-for="row in departmentRows" :key="row.departmentId" class="role-row">
          <label class="checkbox-label">
            <input v-model="row.member" type="checkbox" />
            {{ departmentById(row.departmentId)?.name }}
          </label>
          <label class="checkbox-label">
            <input
              v-model="row.primary"
              type="radio"
              name="primary-department"
              :disabled="!row.member"
              @change="setPrimary(row.departmentId)"
            />
            主部门
          </label>
          <span class="pill">{{ departmentById(row.departmentId)?.code }}</span>
          <select v-model="row.role" :disabled="!row.member">
            <option value="NONE">无部门业务角色</option>
            <option value="BUSINESS_ENTRY">业务录入员</option>
            <option value="DEPARTMENT_HEAD">部门负责人</option>
            <option value="VIEWER">部门只读</option>
          </select>
        </div>

        <div class="toolbar form-actions">
          <button class="button primary" type="submit" :disabled="saving">保存权限</button>
        </div>

        <div class="reset-zone">
          <label>
            重置密码
            <input v-model="resetPassword" type="password" minlength="12" placeholder="至少 12 位" />
          </label>
          <button class="button ghost-dark" type="button" :disabled="saving || resetPassword.length < 12" @click="reset">
            重置并要求下次修改
          </button>
        </div>
      </form>
    </section>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ApiClientError, api } from '@/api/http'
import type { BusinessRole, Department, UserSummary } from '@/types'

type DepartmentRole = BusinessRole | 'NONE'

interface DepartmentAccessRow {
  departmentId: number
  member: boolean
  primary: boolean
  role: DepartmentRole
}

const users = ref<UserSummary[]>([])
const departments = ref<Department[]>([])
const saving = ref(false)
const error = ref('')
const createForm = ref({
  username: '',
  displayName: '',
  initialPassword: '',
  systemAdmin: false
})

const editing = ref<UserSummary | null>(null)
const editSystemAdmin = ref(false)
const businessAdmin = ref(false)
const globalViewer = ref(false)
const departmentRows = ref<DepartmentAccessRow[]>([])
const resetPassword = ref('')

onMounted(async () => {
  await Promise.all([loadUsers(), loadDepartments()])
})

async function loadUsers() {
  try {
    users.value = await api<UserSummary[]>('/api/admin/users')
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

async function loadDepartments() {
  try {
    departments.value = await api<Department[]>('/api/departments')
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

async function createUser() {
  saving.value = true
  error.value = ''
  try {
    await api<UserSummary>('/api/admin/users', {
      method: 'POST',
      body: JSON.stringify(createForm.value)
    })
    createForm.value = {
      username: '',
      displayName: '',
      initialPassword: '',
      systemAdmin: false
    }
    await loadUsers()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function edit(user: UserSummary) {
  error.value = ''
  resetPassword.value = ''
  editing.value = user
  editSystemAdmin.value = user.systemAdmin
  businessAdmin.value = user.businessRoles.some((role) => role.role === 'BUSINESS_ADMIN')
  globalViewer.value = user.businessRoles.some(
    (role) => role.role === 'VIEWER' && role.departmentId === null
  )
  departmentRows.value = departments.value.map((department) => {
    const membership = user.departments.find((item) => item.id === department.id)
    const role = user.businessRoles.find((item) => item.departmentId === department.id)
    return {
      departmentId: department.id,
      member: Boolean(membership),
      primary: Boolean(membership?.primary),
      role: (role?.role ?? 'NONE') as DepartmentRole
    }
  })
}

function setPrimary(departmentId: number) {
  departmentRows.value = departmentRows.value.map((row) => ({
    ...row,
    primary: row.departmentId === departmentId
  }))
}

async function saveAccess() {
  if (!editing.value) {
    return
  }
  saving.value = true
  error.value = ''
  try {
    const memberships = departmentRows.value.filter((row) => row.member)
    const roles: Array<{ role: BusinessRole; departmentId: number | null }> = []
    if (businessAdmin.value) {
      roles.push({ role: 'BUSINESS_ADMIN', departmentId: null })
    }
    if (globalViewer.value) {
      roles.push({ role: 'VIEWER', departmentId: null })
    }
    for (const row of memberships) {
      if (row.role !== 'NONE') {
        roles.push({ role: row.role, departmentId: row.departmentId })
      }
    }

    const updated = await api<UserSummary>(`/api/admin/users/${editing.value.id}/access`, {
      method: 'PUT',
      body: JSON.stringify({
        systemAdmin: editSystemAdmin.value,
        departments: memberships.map((row) => ({
          departmentId: row.departmentId,
          primary: row.primary
        })),
        roles,
        version: editing.value.version
      })
    })
    users.value = users.value.map((item) => item.id === updated.id ? updated : item)
    edit(updated)
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function reset() {
  if (!editing.value) {
    return
  }
  saving.value = true
  error.value = ''
  try {
    await api<void>(`/api/admin/users/${editing.value.id}/reset-password`, {
      method: 'POST',
      body: JSON.stringify({ newPassword: resetPassword.value })
    })
    resetPassword.value = ''
    await loadUsers()
    const refreshed = users.value.find((item) => item.id === editing.value?.id)
    if (refreshed) {
      edit(refreshed)
    }
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function departmentById(id: number) {
  return departments.value.find((department) => department.id === id)
}

function departmentSummary(user: UserSummary) {
  return user.departments.map((item) => item.name).join('、') || '未分配'
}

function roleSummary(user: UserSummary) {
  if (user.businessRoles.length === 0) {
    return '未分配'
  }
  return user.businessRoles.map((role) => {
    const name = {
      BUSINESS_ADMIN: '经营管理员',
      BUSINESS_ENTRY: '录入',
      DEPARTMENT_HEAD: '负责人',
      VIEWER: '只读'
    }[role.role]
    return role.departmentName ? `${role.departmentName}·${name}` : name
  }).join('、')
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
