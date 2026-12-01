<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">PROJECT OPERATIONS</div>
        <h1>项目</h1>
        <p class="muted">维护项目主数据、经营部门和生命周期；合同与经营流水将在后续阶段接入。</p>
      </div>
    </header>

    <div class="tabs" role="tablist">
      <button
        type="button"
        :class="{ active: activeTab === 'projects' }"
        @click="activeTab = 'projects'"
      >
        项目主数据
      </button>
      <button
        type="button"
        :class="{ active: activeTab === 'counterparties' }"
        @click="activeTab = 'counterparties'"
      >
        往来单位
      </button>
    </div>

    <p v-if="error" class="alert error">{{ error }}</p>

    <template v-if="activeTab === 'projects'">
      <section class="panel">
        <div class="section-heading">
          <div>
            <h2>项目列表</h2>
            <p class="muted">项目编号由系统生成，部门在创建后通过受控变更调整。</p>
          </div>
          <button class="button primary" type="button" @click="showCreate = !showCreate">
            {{ showCreate ? '收起新建' : '新建项目' }}
          </button>
        </div>

        <form v-if="showCreate" class="drawer" @submit.prevent="createProject">
          <h3>新建项目</h3>
          <div class="form-grid">
            <label>
              项目名称
              <input v-model.trim="projectForm.name" maxlength="200" required />
            </label>
            <label>
              经营部门
              <select v-model.number="projectForm.departmentId" required @change="loadOwnerOptions">
                <option disabled value="">请选择部门</option>
                <option v-for="department in departments" :key="department.id" :value="department.id">
                  {{ department.code }} · {{ department.name }}
                </option>
              </select>
            </label>
            <label>
              项目负责人
              <select v-model.number="projectForm.ownerId" required>
                <option disabled value="">请选择负责人</option>
                <option v-for="owner in owners" :key="owner.id" :value="owner.id">
                  {{ owner.displayName }}（{{ owner.username }}）
                </option>
              </select>
            </label>
            <label>
              项目类型
              <select v-model="projectForm.projectTypeCode" required>
                <option disabled value="">请选择类型</option>
                <option v-for="type in projectTypes" :key="type.code" :value="type.code">
                  {{ type.name }}
                </option>
              </select>
            </label>
            <label>
              计划开始日期
              <input v-model="projectForm.plannedStartDate" type="date" required />
            </label>
            <label>
              计划结束日期
              <input v-model="projectForm.plannedEndDate" type="date" required />
            </label>
            <label class="span-2">
              项目说明
              <textarea v-model="projectForm.description" maxlength="5000" rows="3" />
            </label>
          </div>
          <div class="form-actions">
            <button class="button primary" :disabled="saving">创建项目</button>
          </div>
        </form>

        <form class="toolbar" @submit.prevent="searchProjects">
          <label>
            关键字
            <input v-model.trim="projectQuery.keyword" placeholder="项目名称或编号" />
          </label>
          <label>
            部门
            <select v-model="projectQuery.departmentId">
              <option value="">全部可见部门</option>
              <option v-for="department in departments" :key="department.id" :value="department.id">
                {{ department.name }}
              </option>
            </select>
          </label>
          <label>
            状态
            <select v-model="projectQuery.status">
              <option value="">全部状态</option>
              <option v-for="(label, value) in PROJECT_STATUS_LABELS" :key="value" :value="value">
                {{ label }}
              </option>
            </select>
          </label>
          <button class="button ghost-dark" type="submit">查询</button>
        </form>

        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>项目</th>
                <th>部门</th>
                <th>负责人</th>
                <th>类型</th>
                <th>计划周期</th>
                <th>状态</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="project in projects" :key="project.id">
                <td>
                  <RouterLink class="table-link" :to="`/business/projects/${project.id}`">
                    {{ project.name }}
                  </RouterLink>
                  <div class="cell-muted">{{ project.code }}</div>
                </td>
                <td>{{ project.department.name }}</td>
                <td>{{ project.owner.displayName }}</td>
                <td>{{ project.type.name }}</td>
                <td>{{ project.plannedStartDate }} 至 {{ project.plannedEndDate }}</td>
                <td>
                  <span class="status-badge" :class="project.status.toLowerCase()">
                    {{ PROJECT_STATUS_LABELS[project.status] }}
                  </span>
                </td>
              </tr>
              <tr v-if="projects.length === 0">
                <td colspan="6" class="muted">没有符合条件的项目。</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="pagination">
          <span>共 {{ projectTotal }} 项</span>
          <button
            class="button ghost-dark compact"
            :disabled="projectQuery.page <= 1"
            @click="changeProjectPage(projectQuery.page - 1)"
          >
            上一页
          </button>
          <span>第 {{ projectQuery.page }} 页</span>
          <button
            class="button ghost-dark compact"
            :disabled="projectQuery.page * projectQuery.size >= projectTotal"
            @click="changeProjectPage(projectQuery.page + 1)"
          >
            下一页
          </button>
        </div>
      </section>
    </template>

    <template v-else>
      <section class="panel">
        <div class="section-heading">
          <div>
            <h2>{{ editingCounterpartyId ? '编辑往来单位' : '新增往来单位' }}</h2>
            <p class="muted">统一维护客户与供应商，后续合同通过编号引用。</p>
          </div>
          <button
            v-if="editingCounterpartyId"
            class="button ghost-dark compact"
            @click="resetCounterpartyForm"
          >
            取消编辑
          </button>
        </div>
        <form class="form-grid" @submit.prevent="saveCounterparty">
          <label>
            单位名称
            <input v-model.trim="counterpartyForm.name" maxlength="200" required />
          </label>
          <label>
            单位类型
            <select v-model="counterpartyForm.partyType">
              <option value="CUSTOMER">客户</option>
              <option value="SUPPLIER">供应商</option>
              <option value="BOTH">客户与供应商</option>
            </select>
          </label>
          <label>
            税号
            <input v-model.trim="counterpartyForm.taxNumber" maxlength="64" />
          </label>
          <label>
            联系人
            <input v-model.trim="counterpartyForm.contactName" maxlength="100" />
          </label>
          <label>
            联系电话
            <input v-model.trim="counterpartyForm.phone" maxlength="50" />
          </label>
          <label v-if="editingCounterpartyId">
            状态
            <select v-model="counterpartyForm.status">
              <option value="ACTIVE">启用</option>
              <option value="INACTIVE">停用</option>
            </select>
          </label>
          <div class="span-2 form-actions">
            <button class="button primary" :disabled="saving">
              {{ editingCounterpartyId ? '保存修改' : '新增单位' }}
            </button>
          </div>
        </form>
      </section>

      <section class="panel">
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>编号</th>
                <th>名称</th>
                <th>类型</th>
                <th>联系人</th>
                <th>税号</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="party in counterparties" :key="party.id">
                <td>{{ party.code }}</td>
                <td>{{ party.name }}</td>
                <td>{{ PARTY_TYPE_LABELS[party.partyType] }}</td>
                <td>{{ party.contactName || '—' }}</td>
                <td>{{ party.taxNumber || '—' }}</td>
                <td>{{ party.status === 'ACTIVE' ? '启用' : '停用' }}</td>
                <td>
                  <button class="button compact ghost-dark" @click="editCounterparty(party)">
                    编辑
                  </button>
                </td>
              </tr>
              <tr v-if="counterparties.length === 0">
                <td colspan="7" class="muted">尚未创建往来单位。</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </template>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { PARTY_TYPE_LABELS, PROJECT_STATUS_LABELS } from '@/project/status'
import type {
  Counterparty,
  CounterpartyStatus,
  CounterpartyType,
  Department,
  PageResponse,
  Project,
  ProjectStatus,
  ProjectType,
  UserOption
} from '@/types'

const auth = useAuthStore()
const router = useRouter()
const activeTab = ref<'projects' | 'counterparties'>('projects')
const error = ref('')
const saving = ref(false)
const showCreate = ref(false)

const departments = ref<Department[]>([])
const projectTypes = ref<ProjectType[]>([])
const owners = ref<UserOption[]>([])
const projects = ref<Project[]>([])
const projectTotal = ref(0)

const projectQuery = ref({
  keyword: '',
  departmentId: '' as number | '',
  status: '' as ProjectStatus | '',
  page: 1,
  size: 20
})

const projectForm = ref(defaultProjectForm())

const counterparties = ref<Counterparty[]>([])
const editingCounterpartyId = ref<number | null>(null)
const editingCounterpartyVersion = ref(0)
const counterpartyForm = ref(defaultCounterpartyForm())

onMounted(async () => {
  try {
    await Promise.all([loadDepartments(), loadProjectTypes(), loadCounterparties()])
    const primary = auth.user?.departments.find((item) => item.primary) ?? auth.user?.departments[0]
    projectForm.value.departmentId = primary?.id ?? ''
    await loadOwnerOptions()
    await loadProjects()
  } catch (reason) {
    error.value = messageOf(reason)
  }
})

async function loadDepartments() {
  departments.value = await api<Department[]>('/api/departments')
}

async function loadProjectTypes() {
  projectTypes.value = await api<ProjectType[]>('/api/project-types?activeOnly=true')
  projectForm.value.projectTypeCode ||= projectTypes.value[0]?.code ?? ''
}

async function loadOwnerOptions() {
  if (!projectForm.value.departmentId) {
    owners.value = []
    return
  }
  owners.value = await api<UserOption[]>(`/api/user-options?departmentId=${projectForm.value.departmentId}`)
  if (!owners.value.some((owner) => owner.id === projectForm.value.ownerId)) {
    projectForm.value.ownerId = owners.value[0]?.id ?? ''
  }
}

async function loadProjects() {
  const params = new URLSearchParams({
    page: String(projectQuery.value.page),
    size: String(projectQuery.value.size)
  })
  if (projectQuery.value.keyword) params.set('keyword', projectQuery.value.keyword)
  if (projectQuery.value.departmentId) params.set('departmentId', String(projectQuery.value.departmentId))
  if (projectQuery.value.status) params.set('status', projectQuery.value.status)
  const result = await api<PageResponse<Project>>(`/api/projects?${params}`)
  projects.value = result.items
  projectTotal.value = result.total
}

async function loadCounterparties() {
  const result = await api<PageResponse<Counterparty>>('/api/counterparties?size=200')
  counterparties.value = result.items
}

function searchProjects() {
  projectQuery.value.page = 1
  void loadProjects()
}

function changeProjectPage(page: number) {
  projectQuery.value.page = page
  void loadProjects()
}

async function createProject() {
  saving.value = true
  error.value = ''
  try {
    const project = await api<Project>('/api/projects', {
      method: 'POST',
      body: JSON.stringify(projectForm.value)
    })
    await router.push(`/business/projects/${project.id}`)
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function saveCounterparty() {
  saving.value = true
  error.value = ''
  try {
    if (editingCounterpartyId.value) {
      await api<Counterparty>(`/api/counterparties/${editingCounterpartyId.value}`, {
        method: 'PUT',
        body: JSON.stringify({
          ...counterpartyForm.value,
          version: editingCounterpartyVersion.value
        })
      })
    } else {
      await api<Counterparty>('/api/counterparties', {
        method: 'POST',
        body: JSON.stringify(counterpartyForm.value)
      })
    }
    resetCounterpartyForm()
    await loadCounterparties()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function editCounterparty(party: Counterparty) {
  editingCounterpartyId.value = party.id
  editingCounterpartyVersion.value = party.version
  counterpartyForm.value = {
    name: party.name,
    partyType: party.partyType,
    taxNumber: party.taxNumber ?? '',
    contactName: party.contactName ?? '',
    phone: party.phone ?? '',
    status: party.status
  }
}

function resetCounterpartyForm() {
  editingCounterpartyId.value = null
  editingCounterpartyVersion.value = 0
  counterpartyForm.value = defaultCounterpartyForm()
}

function defaultProjectForm() {
  return {
    name: '',
    description: '',
    departmentId: '' as number | '',
    ownerId: '' as number | '',
    projectTypeCode: '',
    plannedStartDate: new Date().toISOString().slice(0, 10),
    plannedEndDate: `${new Date().getFullYear()}-12-31`
  }
}

function defaultCounterpartyForm() {
  return {
    name: '',
    partyType: 'CUSTOMER' as CounterpartyType,
    taxNumber: '',
    contactName: '',
    phone: '',
    status: 'ACTIVE' as CounterpartyStatus
  }
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
