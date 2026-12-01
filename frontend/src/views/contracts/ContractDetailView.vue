<template>
  <section v-if="contract" class="page">
    <header class="page-header detail-heading">
      <div>
        <RouterLink class="back-link" to="/business/contracts">← 返回合同列表</RouterLink>
        <div class="eyebrow">{{ contract.code }}</div>
        <h1>{{ contract.name }}</h1>
        <div class="detail-meta">
          <span>{{ CONTRACT_TYPE_LABELS[contract.contractType] }}</span>
          <span>{{ contract.counterparty.name }}</span>
          <span>{{ contract.department.name }}</span>
          <span class="status-badge" :class="contract.status.toLowerCase()">
            {{ CONTRACT_STATUS_LABELS[contract.status] }}
          </span>
        </div>
      </div>
      <div class="action-row">
        <button
          v-if="contract.status === 'DRAFT' && canWrite"
          class="button ghost-dark"
          type="button"
          @click="editing = !editing"
        >
          {{ editing ? '取消编辑' : '编辑草稿' }}
        </button>
        <button
          v-if="contract.status === 'DRAFT' && canApprove"
          class="button primary"
          type="button"
          :disabled="saving"
          @click="activate"
        >
          审批生效
        </button>
        <button
          v-if="contract.status === 'DRAFT' && canWrite"
          class="button danger"
          type="button"
          :disabled="saving"
          @click="changeStatus('VOID')"
        >
          作废草稿
        </button>
        <button
          v-if="contract.status === 'ACTIVE' && canApprove"
          class="button ghost-dark"
          type="button"
          @click="changeStatus('COMPLETED')"
        >
          标记完成
        </button>
        <button
          v-if="contract.status === 'ACTIVE' && canApprove"
          class="button danger"
          type="button"
          @click="changeStatus('TERMINATED')"
        >
          终止合同
        </button>
      </div>
    </header>

    <p v-if="error" class="alert error">{{ error }}</p>

    <section class="metric-strip">
      <article>
        <span>当前含税金额</span>
        <strong>¥ {{ formatMoney(contract.currentAmount.gross) }}</strong>
      </article>
      <article>
        <span>当前不含税金额</span>
        <strong>¥ {{ formatMoney(contract.currentAmount.net) }}</strong>
      </article>
      <article>
        <span>税额</span>
        <strong>¥ {{ formatMoney(contract.currentAmount.tax) }}</strong>
      </article>
      <article>
        <span>项目数量</span>
        <strong>{{ contract.projectAllocations.length }}</strong>
      </article>
    </section>

    <section v-if="editing" class="panel">
      <h2>编辑合同草稿</h2>
      <form class="form-grid" @submit.prevent="saveDraft">
        <label>
          合同名称
          <input v-model.trim="editForm.name" maxlength="300" required />
        </label>
        <label>
          外部合同编号
          <input v-model.trim="editForm.externalContractNo" maxlength="100" />
        </label>
        <label>
          往来单位
          <select v-model.number="editForm.counterpartyId" required>
            <option v-for="party in eligibleCounterparties" :key="party.id" :value="party.id">
              {{ party.name }}
            </option>
          </select>
        </label>
        <label>
          签订日期
          <input v-model="editForm.signDate" type="date" />
        </label>
        <label>
          开始日期
          <input v-model="editForm.startDate" type="date" />
        </label>
        <label>
          结束日期
          <input v-model="editForm.endDate" type="date" />
        </label>
        <label>
          含税金额
          <input v-model.trim="editForm.amountGross" required />
        </label>
        <label>
          税额
          <input v-model.trim="editForm.amountTax" required />
        </label>
        <label>
          不含税金额
          <input v-model.trim="editForm.amountNet" required />
        </label>
        <div class="span-2">
          <div class="section-heading">
            <h3>项目计划分配</h3>
            <button class="button ghost-dark compact" type="button" @click="addEditAllocation">
              添加项目
            </button>
          </div>
          <div v-for="(row, index) in editForm.projectAllocations" :key="index" class="allocation-row">
            <select v-model.number="row.projectId">
              <option value="">请选择项目</option>
              <option v-for="project in projects" :key="project.id" :value="project.id">
                {{ project.code }} · {{ project.name }}
              </option>
            </select>
            <input v-model.trim="row.allocationRatio" placeholder="如 0.600000" />
            <button class="button ghost-dark compact" type="button" @click="removeEditAllocation(index)">
              移除
            </button>
          </div>
        </div>
        <div class="span-2 form-actions">
          <button class="button primary" :disabled="saving">保存草稿</button>
        </div>
      </form>
    </section>

    <div class="detail-grid">
      <section class="panel detail-card">
        <h2>合同信息</h2>
        <dl class="definition-grid compact-grid">
          <div>
            <dt>内部编号</dt>
            <dd>{{ contract.code }}</dd>
          </div>
          <div>
            <dt>外部编号</dt>
            <dd>{{ contract.externalContractNo || '—' }}</dd>
          </div>
          <div>
            <dt>合同部门</dt>
            <dd>{{ contract.department.name }}</dd>
          </div>
          <div>
            <dt>签订日期</dt>
            <dd>{{ contract.signDate || '未填写' }}</dd>
          </div>
          <div>
            <dt>合同周期</dt>
            <dd>{{ contract.startDate || '—' }} 至 {{ contract.endDate || '—' }}</dd>
          </div>
          <div>
            <dt>审批</dt>
            <dd>{{ contract.approvedBy?.displayName || '尚未审批' }}</dd>
          </div>
        </dl>
      </section>

      <section class="panel detail-card">
        <h2>项目计划</h2>
        <div class="allocation-list">
          <div v-for="allocation in contract.projectAllocations" :key="allocation.projectId">
            <div>
              <strong>{{ allocation.projectName }}</strong>
              <span>{{ allocation.projectCode }}</span>
            </div>
            <b>{{ formatPercent(allocation.allocationRatio) }}</b>
          </div>
          <p v-if="contract.projectAllocations.length === 0" class="muted">
            尚未关联项目。收入合同生效前必须完成 100% 分配。
          </p>
        </div>
      </section>
    </div>

    <section v-if="contract.contractType === 'INCOME'" class="panel upcoming-panel">
      <div class="section-heading">
        <div>
          <div class="tabs contract-detail-tabs">
            <button type="button" class="active">发票与应收</button>
            <button type="button" disabled>回款核销 · 下一阶段</button>
          </div>
          <h2>合同发票</h2>
          <p class="muted">仅显示已归属本收入合同的发票；项目分配和部门口径以发票明细为准。</p>
        </div>
        <div class="action-row">
          <RouterLink
            class="button ghost-dark compact"
            :to="{ name: 'revenue', query: { contractId: contract.id } }"
          >
            查看全部
          </RouterLink>
          <RouterLink
            v-if="contract.contractType === 'INCOME' && contract.status === 'ACTIVE' && canWrite"
            class="button primary compact"
            :to="{ name: 'invoice-new', query: { contractId: contract.id } }"
          >
            新建发票
          </RouterLink>
        </div>
      </div>
      <p v-if="invoiceError" class="alert warning">{{ invoiceError }}</p>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>发票</th>
              <th>开票日期</th>
              <th>项目</th>
              <th>不含税金额</th>
              <th>类型 / 状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="invoice in contractInvoices" :key="invoice.id">
              <td>
                <RouterLink
                  class="table-link"
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
                >
                  {{ invoice.invoiceNo || invoice.code || `发票 #${invoice.id}` }}
                </RouterLink>
              </td>
              <td>{{ invoice.invoiceDate || invoice.periodMonth?.slice(0, 7) || '—' }}</td>
              <td>
                {{ invoice.allocations.map((allocation) => invoiceAllocationProject(allocation).name).join('、') || '—' }}
              </td>
              <td class="money">{{ invoiceNetAmount(invoice) }}</td>
              <td>
                <div class="inline-actions">
                  <span class="status-badge" :class="invoice.kind.toLowerCase()">
                    {{ INVOICE_KIND_LABELS[invoice.kind] }}
                  </span>
                  <span class="status-badge" :class="invoice.status.toLowerCase()">
                    {{ INVOICE_STATUS_LABELS[invoice.status] }}
                  </span>
                </div>
              </td>
            </tr>
            <tr v-if="!invoiceError && contractInvoices.length === 0">
              <td colspan="5" class="muted">本收入合同尚未录入发票。</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <section v-if="contract.status === 'ACTIVE' && canWrite" class="panel">
      <h2>提交合同变更</h2>
      <p class="muted">金额变化必须满足“含税变化 = 不含税变化 + 税额变化”。</p>
      <form class="form-grid" @submit.prevent="createChange">
        <label>
          含税金额变化
          <input v-model.trim="changeForm.amountGrossDelta" required />
        </label>
        <label>
          税额变化
          <input v-model.trim="changeForm.amountTaxDelta" required />
        </label>
        <label>
          不含税金额变化
          <input v-model.trim="changeForm.amountNetDelta" required />
        </label>
        <label class="span-2">
          变更原因
          <textarea v-model.trim="changeForm.reason" rows="2" required />
        </label>
        <div class="span-2">
          <label class="checkbox-label">
            <input v-model="changeForm.changeProjects" type="checkbox" />
            同时调整项目计划比例
          </label>
          <template v-if="changeForm.changeProjects">
            <div
              v-for="(row, index) in changeForm.projectAllocations"
              :key="index"
              class="allocation-row"
            >
              <select v-model.number="row.projectId">
                <option value="">请选择项目</option>
                <option v-for="project in projects" :key="project.id" :value="project.id">
                  {{ project.code }} · {{ project.name }}
                </option>
              </select>
              <input v-model.trim="row.allocationRatio" placeholder="如 0.600000" />
              <button
                class="button ghost-dark compact"
                type="button"
                @click="changeForm.projectAllocations.splice(index, 1)"
              >
                移除
              </button>
            </div>
            <button class="button ghost-dark compact" type="button" @click="addChangeAllocation">
              添加项目
            </button>
          </template>
        </div>
        <div class="span-2 form-actions">
          <button class="button primary" :disabled="saving">提交变更审批</button>
        </div>
      </form>
    </section>

    <section class="panel">
      <h2>合同变更记录</h2>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>变更单</th>
              <th>含税变化</th>
              <th>原因</th>
              <th>状态</th>
              <th>审批信息</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="change in changes" :key="change.id">
              <td>{{ change.changeNo }}</td>
              <td class="money">{{ signedMoney(change.amountGrossDelta) }}</td>
              <td>
                {{ change.reason }}
                <div v-if="change.projectAllocations.length" class="cell-muted">
                  项目计划：{{ change.projectAllocations
                    .map((item) => `${item.projectName} ${formatPercent(item.allocationRatio)}`)
                    .join('、') }}
                </div>
              </td>
              <td>
                <span class="status-badge" :class="change.status.toLowerCase()">
                  {{ CONTRACT_CHANGE_STATUS_LABELS[change.status] }}
                </span>
              </td>
              <td>
                {{ change.approvedByName || change.rejectedByName || '—' }}
                <div v-if="change.rejectionReason" class="cell-muted">
                  {{ change.rejectionReason }}
                </div>
              </td>
              <td>
                <div v-if="change.status === 'DRAFT' && canApprove" class="inline-actions">
                  <button class="button compact primary" :disabled="saving" @click="approveChange(change)">
                    批准
                  </button>
                  <button class="button compact ghost-dark" :disabled="saving" @click="rejectChange(change)">
                    拒绝
                  </button>
                </div>
                <span v-else class="muted">—</span>
              </td>
            </tr>
            <tr v-if="changes.length === 0">
              <td colspan="6" class="muted">尚无合同变更。</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </section>

  <section v-else class="page">
    <p v-if="error" class="alert error">{{ error }}</p>
    <p v-else class="muted">正在加载合同…</p>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import {
  CONTRACT_CHANGE_STATUS_LABELS,
  CONTRACT_STATUS_LABELS,
  CONTRACT_TYPE_LABELS
} from '@/contract/labels'
import {
  HIDDEN_AMOUNTS_LABEL,
  INVOICE_KIND_LABELS,
  INVOICE_STATUS_LABELS,
  invoiceAmounts,
  invoiceAllocationProject
} from '@/invoice/labels'
import type {
  Contract,
  ContractChange,
  ContractDetail,
  ContractStatus,
  Counterparty,
  Invoice,
  MoneyView,
  PageResponse,
  Project
} from '@/types'

interface AllocationRow {
  projectId: number | ''
  allocationRatio: string
}

const route = useRoute()
const auth = useAuthStore()
const contractId = Number(route.params.id)
const contract = ref<Contract | null>(null)
const changes = ref<ContractChange[]>([])
const projects = ref<Project[]>([])
const counterparties = ref<Counterparty[]>([])
const contractInvoices = ref<Invoice[]>([])
const editing = ref(false)
const saving = ref(false)
const error = ref('')
const invoiceError = ref('')

const eligibleCounterparties = computed(() => {
  const type = contract.value?.contractType
  if (!type) return []
  return counterparties.value.filter((party) =>
    party.partyType === 'BOTH'
    || party.partyType === (type === 'INCOME' ? 'CUSTOMER' : 'SUPPLIER')
  )
})

const canWrite = computed(() => {
  const user = auth.user
  if (!user || !contract.value) return false
  return user.businessRoles.some((role) =>
    role.role === 'BUSINESS_ADMIN'
    || (role.departmentId === contract.value?.department.id
      && (role.role === 'BUSINESS_ENTRY' || role.role === 'DEPARTMENT_HEAD'))
  )
})

const canApprove = computed(() => {
  const user = auth.user
  if (!user || !contract.value) return false
  return user.businessRoles.some((role) =>
    role.role === 'BUSINESS_ADMIN'
    || (role.role === 'DEPARTMENT_HEAD' && role.departmentId === contract.value?.department.id)
  )
})

const editForm = ref({
  name: '',
  externalContractNo: '',
  counterpartyId: 0,
  amountGross: '',
  amountTax: '',
  amountNet: '',
  signDate: '',
  startDate: '',
  endDate: '',
  projectAllocations: [] as AllocationRow[],
  version: 0
})

const changeForm = ref({
  amountGrossDelta: '0.00',
  amountTaxDelta: '0.00',
  amountNetDelta: '0.00',
  reason: '',
  changeProjects: false,
  projectAllocations: [] as AllocationRow[]
})

onMounted(async () => {
  await load()
  if (contract.value?.contractType === 'INCOME') {
    await loadInvoices()
  }
})

async function load() {
  try {
    const [detail, projectPage, partyPage] = await Promise.all([
      api<ContractDetail>(`/api/contracts/${contractId}`),
      api<PageResponse<Project>>('/api/projects?size=200'),
      api<PageResponse<Counterparty>>('/api/counterparties?status=ACTIVE&size=200')
    ])
    contract.value = detail.contract
    changes.value = detail.changes
    projects.value = projectPage.items
    counterparties.value = partyPage.items
    resetEditForm()
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

async function loadInvoices() {
  invoiceError.value = ''
  try {
    const page = await api<PageResponse<Invoice>>(
      `/api/invoices?contractId=${contractId}&page=1&size=5`
    )
    contractInvoices.value = page.items
  } catch (reason) {
    invoiceError.value = messageOf(reason)
  }
}

function resetEditForm() {
  if (!contract.value) return
  editForm.value = {
    name: contract.value.name,
    externalContractNo: contract.value.externalContractNo ?? '',
    counterpartyId: contract.value.counterparty.id,
    amountGross: contract.value.baseAmount.gross,
    amountTax: contract.value.baseAmount.tax,
    amountNet: contract.value.baseAmount.net,
    signDate: contract.value.signDate ?? '',
    startDate: contract.value.startDate ?? '',
    endDate: contract.value.endDate ?? '',
    projectAllocations: contract.value.projectAllocations.map((item) => ({
      projectId: item.projectId,
      allocationRatio: item.allocationRatio
    })),
    version: contract.value.version
  }
}

function addEditAllocation() {
  editForm.value.projectAllocations.push({ projectId: '', allocationRatio: '' })
}

function removeEditAllocation(index: number) {
  editForm.value.projectAllocations.splice(index, 1)
}

function addChangeAllocation() {
  changeForm.value.projectAllocations.push({ projectId: '', allocationRatio: '' })
}

async function saveDraft() {
  if (!contract.value) return
  saving.value = true
  error.value = ''
  try {
    await api<Contract>(`/api/contracts/${contract.value.id}`, {
      method: 'PUT',
      body: JSON.stringify({
        ...editForm.value,
        projectAllocations: editForm.value.projectAllocations
          .filter((row) => row.projectId && row.allocationRatio)
      })
    })
    editing.value = false
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function activate() {
  if (!contract.value) return
  saving.value = true
  error.value = ''
  try {
    await api<Contract>(`/api/contracts/${contract.value.id}/activate`, {
      method: 'POST',
      body: JSON.stringify({ version: contract.value.version })
    })
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function changeStatus(status: ContractStatus) {
  if (!contract.value || !window.confirm(`确认变更为“${CONTRACT_STATUS_LABELS[status]}”？`)) return
  saving.value = true
  error.value = ''
  try {
    await api<Contract>(`/api/contracts/${contract.value.id}/status`, {
      method: 'POST',
      body: JSON.stringify({ status, version: contract.value.version })
    })
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function createChange() {
  if (!contract.value) return
  saving.value = true
  error.value = ''
  try {
    await api<ContractChange>(`/api/contracts/${contract.value.id}/changes`, {
      method: 'POST',
      body: JSON.stringify({
        amountGrossDelta: changeForm.value.amountGrossDelta,
        amountTaxDelta: changeForm.value.amountTaxDelta,
        amountNetDelta: changeForm.value.amountNetDelta,
        reason: changeForm.value.reason,
        projectAllocations: changeForm.value.changeProjects
          ? changeForm.value.projectAllocations.filter((row) => row.projectId && row.allocationRatio)
          : null
      })
    })
    changeForm.value = {
      amountGrossDelta: '0.00',
      amountTaxDelta: '0.00',
      amountNetDelta: '0.00',
      reason: '',
      changeProjects: false,
      projectAllocations: []
    }
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function approveChange(change: ContractChange) {
  if (!contract.value) return
  saving.value = true
  error.value = ''
  try {
    await api<ContractChange>(
      `/api/contracts/${contract.value.id}/changes/${change.id}/approve`,
      {
        method: 'POST',
        body: JSON.stringify({ version: change.version })
      }
    )
    await load()
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function rejectChange(change: ContractChange) {
  if (!contract.value) return
  const reason = window.prompt('请输入拒绝原因')
  if (!reason) return
  saving.value = true
  error.value = ''
  try {
    await api<ContractChange>(
      `/api/contracts/${contract.value.id}/changes/${change.id}/reject`,
      {
        method: 'POST',
        body: JSON.stringify({ reason })
      }
    )
    await load()
  } catch (reasonValue) {
    error.value = messageOf(reasonValue)
  } finally {
    saving.value = false
  }
}

function formatMoney(value: string) {
  return Number(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
}

function signedMoney(value: string) {
  return Number(value) > 0 ? `+${formatMoney(value)}` : formatMoney(value)
}

function formatPercent(value: string) {
  return `${(Number(value) * 100).toFixed(2)}%`
}

function moneyView(base: MoneyView) {
  return base
}

function invoiceNetAmount(invoice: Invoice) {
  const amounts = invoiceAmounts(invoice)
  return amounts ? `¥ ${formatMoney(amounts.net)}` : HIDDEN_AMOUNTS_LABEL
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
