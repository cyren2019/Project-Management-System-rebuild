<template>
  <section v-if="invoice" class="page">
    <header class="page-header detail-heading">
      <div>
        <RouterLink class="back-link" to="/business/revenue">← 返回发票列表</RouterLink>
        <div class="eyebrow">{{ invoice.code || `INVOICE #${invoice.id}` }}</div>
        <h1>{{ invoiceNumber }}</h1>
        <div class="detail-meta">
          <span class="status-badge" :class="invoice.kind.toLowerCase()">
            {{ INVOICE_KIND_LABELS[invoice.kind] }}
          </span>
          <span class="status-badge" :class="invoice.status.toLowerCase()">
            {{ INVOICE_STATUS_LABELS[invoice.status] }}
          </span>
          <span>{{ invoice.invoiceDate || '开票日期未填写' }}</span>
          <span>期间 {{ invoice.periodMonth?.slice(0, 7) || '—' }}</span>
        </div>
      </div>
      <div class="action-row">
        <RouterLink
          v-if="invoice.status === 'DRAFT' && invoice.kind === 'NORMAL' && canEdit"
          class="button ghost-dark"
          :to="{ name: 'invoice-edit', params: { id: invoice.id } }"
        >
          编辑草稿
        </RouterLink>
        <button
          v-if="invoice.status === 'DRAFT' && canEdit"
          class="button primary"
          type="button"
          :disabled="saving"
          @click="confirmInvoice"
        >
          确认发票
        </button>
        <button
          v-if="invoice.status === 'CONFIRMED' && canEdit"
          class="button danger"
          type="button"
          :disabled="saving"
          @click="voidInvoice"
        >
          作废发票
        </button>
        <button
          v-if="invoice.status === 'CONFIRMED' && invoice.kind === 'NORMAL' && canEdit"
          class="button danger"
          type="button"
          :disabled="saving"
          @click="createRedInvoice"
        >
          红字冲销
        </button>
      </div>
    </header>

    <p v-if="error" class="alert error">{{ error }}</p>
    <p v-if="notice" class="alert success">{{ notice }}</p>

    <section class="metric-strip invoice-metrics">
      <article>
        <span>含税金额</span>
        <strong v-if="amounts">¥ {{ formatMoney(amounts.gross) }}</strong>
        <strong v-else class="muted">{{ HIDDEN_AMOUNTS_LABEL }}</strong>
      </article>
      <article>
        <span>税额</span>
        <strong v-if="amounts">¥ {{ formatMoney(amounts.tax) }}</strong>
        <strong v-else class="muted">{{ HIDDEN_AMOUNTS_LABEL }}</strong>
      </article>
      <article>
        <span>不含税收入</span>
        <strong v-if="amounts">¥ {{ formatMoney(amounts.net) }}</strong>
        <strong v-else class="muted">{{ HIDDEN_AMOUNTS_LABEL }}</strong>
      </article>
      <article>
        <span>项目数量</span>
        <strong>{{ invoice.allocations.length }}</strong>
      </article>
    </section>

    <p v-if="invoice.status === 'VOID'" class="alert warning">
      已作废：{{ invoice.voidReason || '未填写作废原因' }}
      <span v-if="invoice.voidedBy?.displayName || invoice.voidedByName">
        · {{ invoice.voidedBy?.displayName || invoice.voidedByName }}
      </span>
      <span v-if="invoice.voidedAt"> · {{ invoice.voidedAt }}</span>
    </p>

    <div class="detail-grid">
      <section class="panel detail-card">
        <h2>发票信息</h2>
        <dl class="definition-grid compact-grid">
          <div>
            <dt>发票代码</dt>
            <dd>{{ invoice.invoiceCode || '—' }}</dd>
          </div>
          <div>
            <dt>发票号码</dt>
            <dd>{{ invoice.invoiceNo || '—' }}</dd>
          </div>
          <div>
            <dt>开票日期</dt>
            <dd>{{ invoice.invoiceDate || '—' }}</dd>
          </div>
          <div>
            <dt>会计期间</dt>
            <dd>{{ invoice.periodMonth || '—' }}</dd>
          </div>
          <div>
            <dt>收入合同</dt>
            <dd>
              <RouterLink
                class="table-link"
                :to="{ name: 'contract-detail', params: { id: invoice.contract.id } }"
              >
                {{ contractName }}
              </RouterLink>
            </dd>
          </div>
          <div>
            <dt>客户</dt>
            <dd>{{ counterpartyName || '—' }}</dd>
          </div>
          <div>
            <dt>创建时间</dt>
            <dd>{{ invoice.createdAt || '—' }}</dd>
          </div>
          <div>
            <dt>版本</dt>
            <dd>{{ invoice.version }}</dd>
          </div>
        </dl>
      </section>

      <section class="panel detail-card">
        <h2>红字关系</h2>
        <template v-if="invoice.kind === 'RED'">
          <p class="muted">本发票冲减以下已确认普通发票：</p>
          <RouterLink
            v-if="invoice.originalInvoice"
            class="table-link"
            :to="{ name: 'invoice-detail', params: { id: invoice.originalInvoice.id } }"
          >
            {{ invoice.originalInvoice.invoiceNo || invoice.originalInvoice.code || `发票 #${invoice.originalInvoice.id}` }}
          </RouterLink>
          <p v-else class="muted">原发票引用暂不可用。</p>
        </template>
        <template v-else>
          <p class="muted">普通发票确认后不可改写金额或项目分配；如发生真实冲销，请创建红字发票。</p>
          <p v-if="invoice.status === 'CONFIRMED'" class="form-note">
            该发票已进入项目收入和部门应收。红字操作会生成独立负数发票并保留原记录。
          </p>
        </template>
      </section>
    </div>

    <section class="panel upcoming-panel">
      <h2>项目收入分配</h2>
      <p class="muted">会计部门取自分项目发生时的部门快照，不随项目后续调整而重算。</p>
      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>项目</th>
              <th>会计部门</th>
              <th>分配不含税金额</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="allocation in invoice.allocations" :key="allocation.id ?? invoiceAllocationProject(allocation).id">
              <td>
                <RouterLink
                  class="table-link"
                  :to="{ name: 'project-detail', params: { id: invoiceAllocationProject(allocation).id } }"
                >
                  {{ invoiceAllocationProject(allocation).name }}
                </RouterLink>
                <div class="cell-muted">{{ invoiceAllocationProject(allocation).code }}</div>
              </td>
              <td>{{ allocation.accountingDepartment?.name || '未记录' }}</td>
              <td class="money">¥ {{ formatMoney(allocation.allocatedNetAmount) }}</td>
            </tr>
            <tr v-if="invoice.allocations.length === 0">
              <td colspan="3" class="muted">尚未分配项目。</td>
            </tr>
          </tbody>
          <tfoot>
            <tr>
              <th colspan="2">分配合计</th>
              <th class="money">¥ {{ formatMoney(allocationTotal) }}</th>
            </tr>
          </tfoot>
        </table>
      </div>
    </section>
  </section>

  <section v-else class="page">
    <p v-if="error" class="alert error">{{ error }}</p>
    <p v-else class="muted">正在加载发票…</p>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import {
  HIDDEN_AMOUNTS_LABEL,
  INVOICE_KIND_LABELS,
  INVOICE_STATUS_LABELS,
  allocationCents,
  formatCents,
  invoiceAmounts,
  invoiceAllocationProject
} from '@/invoice/labels'
import { useAuthStore } from '@/stores/auth'
import type { Contract, Invoice } from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const invoice = ref<Invoice | null>(null)
const error = ref('')
const notice = ref('')
const saving = ref(false)

const amounts = computed(() => invoice.value ? invoiceAmounts(invoice.value) : null)
const invoiceNumber = computed(() => {
  if (!invoice.value) return ''
  return invoice.value.invoiceNo || invoice.value.code || `发票 #${invoice.value.id}`
})
const contractName = computed(() => {
  if (!invoice.value) return ''
  return invoice.value.contract.name || invoice.value.contract.code || '—'
})
const counterpartyName = computed(() => {
  const contract = invoice.value?.contract as Partial<Contract> | undefined
  return contract?.counterparty?.name || ''
})
const allocationTotal = computed(() => formatCents(
  allocationCents(invoice.value?.allocations ?? []) ?? 0n
))
const invoiceDepartmentId = computed(() => {
  if (!invoice.value) return null
  const contract = invoice.value.contract as Partial<Contract>
  return contract.department?.id
    ?? invoice.value.allocations.find((item) => item.accountingDepartment)?.accountingDepartment?.id
    ?? null
})
const canEdit = computed(() => {
  const user = auth.user
  if (!user) return false
  return user.businessRoles.some((role) => (
    role.role === 'BUSINESS_ADMIN'
    || (role.departmentId === invoiceDepartmentId.value
      && (role.role === 'BUSINESS_ENTRY' || role.role === 'DEPARTMENT_HEAD'))
  ))
})

onMounted(loadInvoice)

async function loadInvoice() {
  try {
    invoice.value = await api<Invoice>(`/api/invoices/${route.params.id}`)
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

async function confirmInvoice() {
  if (!invoice.value) return
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    await api<Invoice>(`/api/invoices/${invoice.value.id}/confirm`, {
      method: 'POST',
      body: JSON.stringify({ version: invoice.value.version })
    })
    await loadInvoice()
    notice.value = '发票已确认，并进入项目收入和应收余额。'
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

async function voidInvoice() {
  if (!invoice.value) return
  const reason = window.prompt('请输入作废原因。作废记录会永久保留。')
  if (!reason?.trim()) return
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    await api<Invoice>(`/api/invoices/${invoice.value.id}/void`, {
      method: 'POST',
      body: JSON.stringify({ reason: reason.trim(), version: invoice.value.version })
    })
    await loadInvoice()
    notice.value = '发票已作废。'
  } catch (reasonValue) {
    error.value = messageOf(reasonValue)
  } finally {
    saving.value = false
  }
}

async function createRedInvoice() {
  if (!invoice.value) return
  if (!window.confirm('确认创建红字发票？新发票将复制本发票的项目分配并转为负数。')) return
  saving.value = true
  error.value = ''
  notice.value = ''
  try {
    const response = await api<Invoice | { invoice: Invoice }>(
      `/api/invoices/${invoice.value.id}/red`,
      {
        method: 'POST',
        body: JSON.stringify({})
      }
    )
    const red = 'invoice' in response ? response.invoice : response
    await router.push({ name: 'invoice-detail', params: { id: red.id } })
  } catch (reason) {
    error.value = messageOf(reason)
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

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
