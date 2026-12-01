<template>
  <section v-if="project" class="page">
    <header class="page-header detail-heading">
      <div>
        <RouterLink class="back-link" to="/business/projects">← 返回项目列表</RouterLink>
        <div class="eyebrow">{{ project.code }}</div>
        <h1>{{ project.name }}</h1>
        <div class="detail-meta">
          <span>{{ project.department.name }}</span>
          <span>{{ project.owner.displayName }}</span>
          <span>{{ project.type.name }}</span>
          <span class="status-badge" :class="project.status.toLowerCase()">
            {{ PROJECT_STATUS_LABELS[project.status] }}
          </span>
        </div>
      </div>
      <div class="action-row">
        <button class="button ghost-dark" type="button" @click="editing = !editing">
          {{ editing ? '取消编辑' : '编辑项目' }}
        </button>
        <button
          v-for="next in nextStatuses"
          :key="next"
          class="button primary"
          type="button"
          :disabled="saving"
          @click="changeStatus(next)"
        >
          {{ transitionLabel(next) }}
        </button>
        <button
          v-if="project.status === 'DRAFT'"
          class="button danger"
          type="button"
          :disabled="saving"
          @click="deleteDraft"
        >
          删除草稿
        </button>
      </div>
    </header>

    <p v-if="error" class="alert error">{{ error }}</p>

    <section v-if="editing" class="panel">
      <h2>编辑项目</h2>
      <form class="form-grid" @submit.prevent="saveProject">
        <label>
          项目名称
          <input v-model.trim="editForm.name" maxlength="200" required />
        </label>
        <label>
          项目类型
          <select v-model="editForm.projectTypeCode" required>
            <option v-for="type in projectTypes" :key="type.code" :value="type.code">
              {{ type.name }}
            </option>
          </select>
        </label>
        <label>
          项目负责人
          <select v-model.number="editForm.ownerId" required>
            <option v-for="owner in owners" :key="owner.id" :value="owner.id">
              {{ owner.displayName }}
            </option>
          </select>
        </label>
        <label>
          计划开始日期
          <input v-model="editForm.plannedStartDate" type="date" required />
        </label>
        <label>
          计划结束日期
          <input v-model="editForm.plannedEndDate" type="date" required />
        </label>
        <label class="span-2">
          项目说明
          <textarea v-model="editForm.description" rows="4" maxlength="5000" />
        </label>
        <div class="span-2 form-actions">
          <button class="button primary" :disabled="saving">保存修改</button>
        </div>
      </form>
    </section>

    <div class="detail-grid">
      <section class="panel detail-card">
        <h2>项目信息</h2>
        <dl class="definition-grid compact-grid">
          <div>
            <dt>项目编号</dt>
            <dd>{{ project.code }}</dd>
          </div>
          <div>
            <dt>经营部门</dt>
            <dd>{{ project.department.name }}</dd>
          </div>
          <div>
            <dt>负责人</dt>
            <dd>{{ project.owner.displayName }}</dd>
          </div>
          <div>
            <dt>项目类型</dt>
            <dd>{{ project.type.name }}</dd>
          </div>
          <div>
            <dt>计划周期</dt>
            <dd>{{ project.plannedStartDate }} 至 {{ project.plannedEndDate }}</dd>
          </div>
          <div>
            <dt>实际结束</dt>
            <dd>{{ project.actualEndDate || '—' }}</dd>
          </div>
        </dl>
        <p class="description">{{ project.description || '暂无项目说明。' }}</p>
      </section>

      <section class="panel detail-card">
        <h2>部门变更</h2>
        <p class="muted">
          部门变更只允许经营管理员执行，历史业务将继续保留原发生部门。
        </p>
        <form
          v-if="auth.isBusinessAdmin"
          class="form-stack compact-form"
          @submit.prevent="changeDepartment"
        >
          <label>
            目标部门
            <select v-model.number="departmentChange.departmentId" required>
              <option disabled value="">请选择部门</option>
              <option
                v-for="department in departments.filter((item) => item.id !== project?.department.id)"
                :key="department.id"
                :value="department.id"
              >
                {{ department.name }}
              </option>
            </select>
          </label>
          <label>
            生效日期
            <input v-model="departmentChange.effectiveDate" type="date" required />
          </label>
          <label>
            变更原因
            <textarea v-model.trim="departmentChange.reason" rows="2" required maxlength="1000" />
          </label>
          <button class="button ghost-dark" :disabled="saving">提交部门变更</button>
        </form>

        <div class="history-list">
          <div v-for="item in departmentHistory" :key="item.id" class="history-item">
            <div>
              <strong>{{ item.fromDepartment.name }} → {{ item.toDepartment.name }}</strong>
              <span>{{ item.effectiveDate }}</span>
            </div>
            <p>{{ item.reason }}</p>
            <small>{{ item.changedByName }} · {{ formatDateTime(item.changedAt) }}</small>
          </div>
          <p v-if="departmentHistory.length === 0" class="muted">尚无部门变更记录。</p>
        </div>
      </section>
    </div>

    <section class="panel upcoming-panel">
      <h2>后续经营信息</h2>
      <p class="muted">
        合同计划金额、累计开票收入、项目成本与经营贡献将在合同和经营流水模块接入后显示。
      </p>
    </section>
  </section>

  <section v-else class="page">
    <p v-if="error" class="alert error">{{ error }}</p>
    <p v-else class="muted">正在加载项目…</p>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { nextProjectStatuses, PROJECT_STATUS_LABELS } from '@/project/status'
import type {
  Department,
  Project,
  ProjectDepartmentHistory,
  ProjectStatus,
  ProjectType,
  UserOption
} from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const projectId = Number(route.params.id)

const project = ref<Project | null>(null)
const projectTypes = ref<ProjectType[]>([])
const owners = ref<UserOption[]>([])
const departments = ref<Department[]>([])
const departmentHistory = ref<ProjectDepartmentHistory[]>([])
const editing = ref(false)
const saving = ref(false)
const error = ref('')

const editForm = ref({
  name: '',
  description: '',
  ownerId: 0,
  projectTypeCode: '',
  plannedStartDate: '',
  plannedEndDate: '',
  version: 0
})

const departmentChange = ref({
  departmentId: '' as number | '',
  effectiveDate: today(),
  reason: '',
  version: 0
})

const nextStatuses = computed(() =>
  project.value ? nextProjectStatuses(project.value.status) : []
)

onMounted(load)

async function load() {
  error.value = ''
  try {
    const [loadedProject, loadedTypes, loadedDepartments, history] = await Promise.all([
      api<Project>(`/api/projects/${projectId}`),
      api<ProjectType[]>('/api/project-types?activeOnly=true'),
      api<Department[]>('/api/departments'),
      api<ProjectDepartmentHistory[]>(`/api/projects/${projectId}/department-history`)
    ])
    project.value = loadedProject
    projectTypes.value = loadedTypes
    departments.value = loadedDepartments
    departmentHistory.value = history
    owners.value = await api<UserOption[]>(
      `/api/user-options?departmentId=${loadedProject.department.id}`
    )
    resetEditForm()
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

function resetEditForm() {
  if (!project.value) return
  editForm.value = {
    name: project.value.name,
    description: project.value.description ?? '',
    ownerId: project.value.owner.id,
    projectTypeCode: project.value.type.code,
    plannedStartDate: project.value.plannedStartDate,
    plannedEndDate: project.value.plannedEndDate,
    version: project.value.version
  }
  departmentChange.value.version = project.value.version
}

async function saveProject() {
  if (!project.value) return
  saving.value = true
  error.value = ''
  try {
    project.value = await api<Project>(`/api/projects/${project.value.id}`, {
      method: 'PUT',
      body: JSON.stringify(editForm.value)
    })
    editing.value = false
    resetEditForm()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function changeStatus(status: ProjectStatus) {
  if (!project.value || !window.confirm(`确认将项目变更为“${PROJECT_STATUS_LABELS[status]}”？`)) {
    return
  }
  saving.value = true
  error.value = ''
  try {
    project.value = await api<Project>(`/api/projects/${project.value.id}/status`, {
      method: 'POST',
      body: JSON.stringify({
        status,
        effectiveDate: today(),
        version: project.value.version
      })
    })
    resetEditForm()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function changeDepartment() {
  if (!project.value) return
  saving.value = true
  error.value = ''
  try {
    project.value = await api<Project>(`/api/projects/${project.value.id}/department-change`, {
      method: 'POST',
      body: JSON.stringify(departmentChange.value)
    })
    departmentChange.value = {
      departmentId: '',
      effectiveDate: today(),
      reason: '',
      version: project.value.version
    }
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function deleteDraft() {
  if (!project.value || !window.confirm('确认删除该草稿项目？')) return
  saving.value = true
  error.value = ''
  try {
    await api<void>(`/api/projects/${project.value.id}`, { method: 'DELETE' })
    await router.push('/business/projects')
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function transitionLabel(status: ProjectStatus) {
  return {
    DRAFT: PROJECT_STATUS_LABELS.DRAFT,
    IN_PROGRESS: '开始执行',
    COMPLETED: '标记完成',
    TERMINATED: '终止项目',
    ARCHIVED: '归档项目'
  }[status] ?? PROJECT_STATUS_LABELS[status]
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(new Date(value))
}

function today() {
  return new Date().toISOString().slice(0, 10)
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
