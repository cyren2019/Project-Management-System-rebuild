<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">CONTRACT LIFECYCLE</div>
        <h1>合同</h1>
        <p class="muted">维护收入、外委与采购合同，审批合同生效并建立项目计划比例。</p>
      </div>
      <button class="button primary" type="button" @click="showCreate = !showCreate">
        {{ showCreate ? '收起新建' : '新建合同' }}
      </button>
    </header>

    <p v-if="error" class="alert error">{{ error }}</p>

    <section v-if="showCreate" class="panel">
      <h2>新建合同</h2>
      <form class="form-grid" @submit.prevent="createContract">
        <label>
          合同名称
          <input v-model.trim="form.name" maxlength="300" required />
        </label>
        <label>
          外部合同编号
          <input v-model.trim="form.externalContractNo" maxlength="100" />
        </label>
        <label>
          合同类型
          <select v-model="form.contractType" @change="onTypeChange">
            <option v-for="(label, value) in CONTRACT_TYPE_LABELS" :key="value" :value="value">
              {{ label }}
            </option>
          </select>
        </label>
        <label>
          合同部门
          <select v-model.number="form.departmentId" required>
            <option disabled value="">请选择部门</option>
            <option v-for="department in departments" :key="department.id" :value="department.id">
              {{ department.name }}
            </option>
          </select>
        </label>
        <label>
          往来单位
          <select v-model.number="form.counterpartyId" required>
            <option disabled value="">请选择单位</option>
            <option v-for="party in eligibleCounterparties" :key="party.id" :value="party.id">
              {{ party.name }}（{{ party.code }}）
            </option>
          </select>
        </label>
        <label>
          签订日期
          <input v-model="form.signDate" type="date" />
        </label>
        <label>
          开始日期
          <input v-model="form.startDate" type="date" />
        </label>
        <label>
          结束日期
          <input v-model="form.endDate" type="date" />
        </label>
        <label>
          含税金额
          <input v-model.trim="form.amountGross" inputmode="decimal" placeholder="0.00" required />
        </label>
        <label>
          税额
          <input v-model.trim="form.amountTax" inputmode="decimal" placeholder="0.00" required />
        </label>
        <label>
          不含税金额
          <input v-model.trim="form.amountNet" inputmode="decimal" placeholder="0.00" required />
        </label>

        <div class="span-2">
          <div class="section-heading">
            <div>
              <h3>项目计划分配</h3>
              <p class="muted">合同生效时，存在项目分配的比例合计必须为 100%。</p>
            </div>
            <button class="button ghost-dark compact" type="button" @click="addAllocation">
              添加项目
            </button>
          </div>
          <div
            v-for="(row, index) in form.projectAllocations"
            :key="index"
            class="allocation-row"
          >
            <select v-model.number="row.projectId">
              <option value="">请选择项目</option>
              <option v-for="project in projects" :key="project.id" :value="project.id">
                {{ project.code }} · {{ project.name }}
              </option>
            </select>
            <input v-model.trim="row.allocationRatio" inputmode="decimal" placeholder="如 0.600000" />
            <button class="button ghost-dark compact" type="button" @click="removeAllocation(index)">
              移除
            </button>
          </div>
        </div>

        <div class="span-2 form-actions">
          <button class="button primary" :disabled="saving">保存草稿</button>
        </div>
      </form>
    </section>

    <section class="panel">
      <form class="toolbar" @submit.prevent="search">
        <label>
          关键字
          <input v-model.trim="query.keyword" placeholder="合同名称、编号" />
        </label>
        <label>
          部门
          <select v-model="query.departmentId">
            <option value="">全部可见部门</option>
            <option v-for="department in departments" :key="department.id" :value="department.id">
              {{ department.name }}
            </option>
          </select>
        </label>
        <label>
          类型
          <select v-model="query.type">
            <option value="">全部类型</option>
            <option v-for="(label, value) in CONTRACT_TYPE_LABELS" :key="value" :value="value">
              {{ label }}
            </option>
          </select>
        </label>
        <label>
          状态
          <select v-model="query.status">
            <option value="">全部状态</option>
            <option v-for="(label, value) in CONTRACT_STATUS_LABELS" :key="value" :value="value">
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
              <th>合同</th>
              <th>类型</th>
              <th>往来单位</th>
              <th>部门</th>
              <th>当前金额</th>
              <th>状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="contract in contracts" :key="contract.id">
              <td>
                <RouterLink class="table-link" :to="`/business/contracts/${contract.id}`">
                  {{ contract.name }}
                </RouterLink>
                <div class="cell-muted">{{ contract.code }}</div>
              </td>
              <td>{{ CONTRACT_TYPE_LABELS[contract.contractType] }}</td>
              <td>{{ contract.counterparty.name }}</td>
              <td>{{ contract.department.name }}</td>
              <td class="money">¥ {{ formatMoney(contract.currentAmount.gross) }}</td>
              <td>
                <span class="status-badge" :class="contract.status.toLowerCase()">
                  {{ CONTRACT_STATUS_LABELS[contract.status] }}
                </span>
              </td>
            </tr>
            <tr v-if="contracts.length === 0">
              <td colspan="6" class="muted">没有符合条件的合同。</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="pagination">
        <span>共 {{ total }} 项</span>
        <button class="button ghost-dark compact" :disabled="query.page <= 1" @click="goPage(query.page - 1)">
          上一页
        </button>
        <span>第 {{ query.page }} 页</span>
        <button
          class="button ghost-dark compact"
          :disabled="query.page * query.size >= total"
          @click="goPage(query.page + 1)"
        >
          下一页
        </button>
      </div>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  CONTRACT_STATUS_LABELS,
  CONTRACT_TYPE_LABELS
} from '@/contract/labels'
import type {
  Contract,
  ContractDetail,
  ContractStatus,
  ContractType,
  Counterparty,
  Department,
  PageResponse,
  Project
} from '@/types'

interface AllocationRow {
  projectId: number | ''
  allocationRatio: string
}

const router = useRouter()
const auth = useAuthStore()
const error = ref('')
const saving = ref(false)
const showCreate = ref(false)
const departments = ref<Department[]>([])
const counterparties = ref<Counterparty[]>([])
const projects = ref<Project[]>([])
const contracts = ref<Contract[]>([])
const total = ref(0)
const query = ref({
  keyword: '',
  departmentId: '' as number | '',
  type: '' as ContractType | '',
  status: '' as ContractStatus | '',
  page: 1,
  size: 20
})
const form = ref(defaultForm())

const eligibleCounterparties = computed(() => {
  const wantsSupplier = form.value.contractType !== 'INCOME'
  return counterparties.value.filter((party) =>
    party.status === 'ACTIVE'
    && (party.partyType === 'BOTH' || party.partyType === (wantsSupplier ? 'SUPPLIER' : 'CUSTOMER'))
  )
})

onMounted(async () => {
  try {
    const [loadedDepartments, partyPage, projectPage] = await Promise.all([
      api<Department[]>('/api/departments'),
      api<PageResponse<Counterparty>>('/api/counterparties?status=ACTIVE&size=200'),
      api<PageResponse<Project>>('/api/projects?size=200')
    ])
    departments.value = loadedDepartments
    counterparties.value = partyPage.items
    projects.value = projectPage.items
    const primary = auth.user?.departments.find((item) => item.primary) ?? auth.user?.departments[0]
    form.value.departmentId = primary?.id ?? ''
    await loadContracts()
  } catch (reason) {
    error.value = messageOf(reason)
  }
})

async function loadContracts() {
  const params = new URLSearchParams({
    page: String(query.value.page),
    size: String(query.value.size)
  })
  if (query.value.keyword) params.set('keyword', query.value.keyword)
  if (query.value.departmentId) params.set('departmentId', String(query.value.departmentId))
  if (query.value.type) params.set('type', query.value.type)
  if (query.value.status) params.set('status', query.value.status)
  const result = await api<PageResponse<Contract>>(`/api/contracts?${params}`)
  contracts.value = result.items
  total.value = result.total
}

function search() {
  query.value.page = 1
  void loadContracts()
}

function goPage(page: number) {
  query.value.page = page
  void loadContracts()
}

function onTypeChange() {
  if (!eligibleCounterparties.value.some((party) => party.id === form.value.counterpartyId)) {
    form.value.counterpartyId = ''
  }
}

function addAllocation() {
  form.value.projectAllocations.push({ projectId: '', allocationRatio: '' })
}

function removeAllocation(index: number) {
  form.value.projectAllocations.splice(index, 1)
}

async function createContract() {
  saving.value = true
  error.value = ''
  try {
    const request = {
      ...form.value,
      projectAllocations: form.value.projectAllocations
        .filter((row) => row.projectId && row.allocationRatio)
        .map((row) => ({
          projectId: row.projectId,
          allocationRatio: row.allocationRatio
        }))
    }
    const created = await api<ContractDetail>('/api/contracts', {
      method: 'POST',
      body: JSON.stringify(request)
    })
    await router.push(`/business/contracts/${created.contract.id}`)
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function defaultForm() {
  return {
    name: '',
    externalContractNo: '',
    contractType: 'INCOME' as ContractType,
    counterpartyId: '' as number | '',
    departmentId: '' as number | '',
    amountGross: '',
    amountTax: '0.00',
    amountNet: '',
    signDate: '',
    startDate: '',
    endDate: '',
    projectAllocations: [] as AllocationRow[]
  }
}

function formatMoney(value: string) {
  return Number(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
