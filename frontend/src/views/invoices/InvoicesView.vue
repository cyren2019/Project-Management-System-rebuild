<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">INVOICE &amp; RECEIVABLE FOUNDATION</div>
        <h1>收入回款</h1>
        <p class="muted">
          管理普通发票、红字冲销和项目收入归属。回款核销将在下一阶段接入同一应收口径。
        </p>
      </div>
      <button
        v-if="activeTab === 'invoices' && canWriteBusiness"
        class="button primary"
        type="button"
        @click="openNew"
      >
        新建发票
      </button>
    </header>

    <div class="tabs" role="tablist" aria-label="收入回款模块">
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'invoices'"
        :class="{ active: activeTab === 'invoices' }"
        @click="activeTab = 'invoices'"
      >
        发票与应收
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activeTab === 'receipts'"
        :class="{ active: activeTab === 'receipts' }"
        @click="activeTab = 'receipts'"
      >
        回款核销
      </button>
    </div>

    <p v-if="error" class="alert error">{{ error }}</p>

    <section v-if="activeTab === 'receipts'" class="panel empty-state">
      <div>
        <span class="pill">下一阶段</span>
        <h2>回款核销尚未开放</h2>
        <p class="muted">
          当前版本先建立发票确认、项目收入分配和红字冲销。回款到账、预收和发票核销将在
          应收账款基础稳定后接入。
        </p>
      </div>
    </section>

    <section v-else class="panel">
      <form class="toolbar" @submit.prevent="search">
        <label>
          关键字
          <input v-model.trim="query.keyword" placeholder="发票号码或合同" />
        </label>
        <label>
          收入合同
          <select v-model="query.contractId">
            <option value="">全部收入合同</option>
            <option v-for="contract in contracts" :key="contract.id" :value="String(contract.id)">
              {{ contract.code }} · {{ contract.name }}
            </option>
          </select>
        </label>
        <label>
          部门
          <select v-model="query.departmentId">
            <option value="">全部可见部门</option>
            <option v-for="department in departments" :key="department.id" :value="String(department.id)">
              {{ department.name }}
            </option>
          </select>
        </label>
        <label>
          类型
          <select v-model="query.kind">
            <option value="">全部类型</option>
            <option v-for="(label, value) in INVOICE_KIND_LABELS" :key="value" :value="value">
              {{ label }}
            </option>
          </select>
        </label>
        <label>
          状态
          <select v-model="query.status">
            <option value="">全部状态</option>
            <option v-for="(label, value) in INVOICE_STATUS_LABELS" :key="value" :value="value">
              {{ label }}
            </option>
          </select>
        </label>
        <button class="button ghost-dark" type="submit" :disabled="loading">
          查询
        </button>
      </form>

      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>发票</th>
              <th>收入合同</th>
              <th>项目归属</th>
              <th>期间</th>
              <th>不含税金额</th>
              <th>含税金额</th>
              <th>类型 / 状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="invoice in invoices" :key="invoice.id">
              <td>
                <RouterLink
                  class="table-link"
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
                >
                  {{ invoiceNumber(invoice) }}
                </RouterLink>
                <div class="cell-muted">{{ invoice.code || `#${invoice.id}` }}</div>
              </td>
              <td>
                {{ contractName(invoice) }}
                <div v-if="counterpartyName(invoice)" class="cell-muted">
                  {{ counterpartyName(invoice) }}
                </div>
              </td>
              <td>
                <span>{{ allocationSummary(invoice) }}</span>
                <div class="cell-muted">{{ departmentSummary(invoice) }}</div>
              </td>
              <td>{{ invoice.periodMonth?.slice(0, 7) || invoice.invoiceDate || '—' }}</td>
              <td class="money">{{ amountText(invoice, 'net') }}</td>
              <td class="money">{{ amountText(invoice, 'gross') }}</td>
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
            <tr v-if="!loading && invoices.length === 0">
              <td colspan="7" class="muted">没有符合条件的发票。</td>
            </tr>
            <tr v-if="loading">
              <td colspan="7" class="muted">正在加载发票…</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="pagination">
        <span>共 {{ total }} 张</span>
        <button
          class="button ghost-dark compact"
          type="button"
          :disabled="query.page <= 1 || loading"
          @click="goPage(query.page - 1)"
        >
          上一页
        </button>
        <span>第 {{ query.page }} 页</span>
        <button
          class="button ghost-dark compact"
          type="button"
          :disabled="query.page * query.size >= total || loading"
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
import { useRoute, useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import {
  HIDDEN_AMOUNTS_LABEL,
  INVOICE_KIND_LABELS,
  INVOICE_STATUS_LABELS,
  invoiceAmounts,
  invoiceAllocationProject
} from '@/invoice/labels'
import { useAuthStore } from '@/stores/auth'
import type {
  Contract,
  Department,
  Invoice,
  InvoiceKind,
  InvoiceStatus,
  PageResponse
} from '@/types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const activeTab = ref<'invoices' | 'receipts'>('invoices')
const invoices = ref<Invoice[]>([])
const contracts = ref<Contract[]>([])
const departments = ref<Department[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref('')

const canWriteBusiness = computed(() => auth.user?.businessRoles.some((role) => (
  role.role === 'BUSINESS_ADMIN'
  || ((role.role === 'BUSINESS_ENTRY' || role.role === 'DEPARTMENT_HEAD')
    && role.departmentId !== null)
)) === true)

const query = ref({
  keyword: '',
  contractId: route.query.contractId ? String(route.query.contractId) : '',
  departmentId: '',
  kind: '' as InvoiceKind | '',
  status: '' as InvoiceStatus | '',
  page: 1,
  size: 20
})

onMounted(async () => {
  try {
    const [contractPage, departmentList] = await Promise.all([
      api<PageResponse<Contract>>('/api/contracts?type=INCOME&size=200'),
      api<Department[]>('/api/departments')
    ])
    contracts.value = contractPage.items
    departments.value = departmentList
    await loadInvoices()
  } catch (reason) {
    error.value = messageOf(reason)
  }
})

async function loadInvoices() {
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({
      page: String(query.value.page),
      size: String(query.value.size)
    })
    if (query.value.keyword) params.set('keyword', query.value.keyword)
    if (query.value.contractId) params.set('contractId', query.value.contractId)
    if (query.value.departmentId) params.set('departmentId', query.value.departmentId)
    if (query.value.kind) params.set('kind', query.value.kind)
    if (query.value.status) params.set('status', query.value.status)
    const result = await api<PageResponse<Invoice>>(`/api/invoices?${params}`)
    invoices.value = result.items
    total.value = result.total
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    loading.value = false
  }
}

function search() {
  query.value.page = 1
  void loadInvoices()
}

function goPage(page: number) {
  query.value.page = page
  void loadInvoices()
}

function openNew() {
  void router.push({
    name: 'invoice-new',
    query: query.value.contractId ? { contractId: query.value.contractId } : {}
  })
}

function invoiceNumber(invoice: Invoice) {
  return invoice.invoiceNo || invoice.code || `发票 #${invoice.id}`
}

function contractName(invoice: Invoice) {
  return invoice.contract.name || invoice.contract.code || '—'
}

function counterpartyName(invoice: Invoice) {
  const contract = invoice.contract as Partial<Contract>
  return contract.counterparty?.name ?? ''
}

function allocationSummary(invoice: Invoice) {
  const names = invoice.allocations
    .map((allocation) => invoiceAllocationProject(allocation).name)
    .filter(Boolean)
  if (names.length === 0) return '未分配'
  return names.length <= 2 ? names.join('、') : `${names.slice(0, 2).join('、')} 等 ${names.length} 项`
}

function departmentSummary(invoice: Invoice) {
  const names = invoice.allocations
    .map((allocation) => allocation.accountingDepartment?.name)
    .filter((name): name is string => Boolean(name))
  return [...new Set(names)].join('、') || '部门待确认'
}

function amountText(invoice: Invoice, field: 'gross' | 'net') {
  const amounts = invoiceAmounts(invoice)
  return amounts ? `¥ ${formatMoney(amounts[field])}` : HIDDEN_AMOUNTS_LABEL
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
