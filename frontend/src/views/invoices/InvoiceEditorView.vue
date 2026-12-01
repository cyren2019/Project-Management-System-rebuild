<template>
  <section class="page">
    <header class="page-header">
      <div>
        <RouterLink class="back-link" to="/business/revenue">← 返回发票列表</RouterLink>
        <div class="eyebrow">{{ invoiceId ? 'EDIT INVOICE DRAFT' : 'NEW INVOICE' }}</div>
        <h1>{{ invoiceId ? '编辑发票草稿' : '新建发票' }}</h1>
        <p class="muted">
          普通发票用于确认项目收入；红字发票必须关联已确认的普通发票，并以负数金额冲销。
        </p>
      </div>
    </header>

    <p v-if="error" class="alert error">{{ error }}</p>
    <p v-if="loading" class="muted">正在加载发票资料…</p>

    <form v-else class="panel form-grid" @submit.prevent="submit">
      <label>
        发票类型
        <select v-model="form.kind" @change="onKindChange">
          <option v-for="(label, value) in INVOICE_KIND_LABELS" :key="value" :value="value">
            {{ label }}
          </option>
        </select>
      </label>
      <label>
        收入合同
        <select
          v-model="form.contractId"
          required
          :disabled="form.kind === 'RED'"
          @change="onContractChange"
        >
          <option value="">请选择生效收入合同</option>
          <option v-for="contract in contracts" :key="contract.id" :value="String(contract.id)">
            {{ contract.code }} · {{ contract.name }}
          </option>
        </select>
      </label>

      <template v-if="form.kind === 'RED'">
        <label class="span-2">
          被冲销的已确认普通发票
          <select v-model="form.originalInvoiceId" required @change="onOriginalChange">
            <option value="">请选择原发票</option>
            <option v-for="invoice in originalInvoices" :key="invoice.id" :value="String(invoice.id)">
              {{ invoiceNumber(invoice) }} · {{ contractName(invoice) }} ·
              {{ originalInvoiceNetText(invoice) }}
            </option>
          </select>
          <span class="form-note">
            选择后将复制原发票的合同、金额和项目分配，并转为负数；保存前仍可核对。
          </span>
          <span v-if="originalInvoices.length === 0" class="alert warning">
            当前没有可冲销的已确认普通发票，请先完成普通发票确认。
          </span>
        </label>
      </template>

      <label>
        发票代码
        <input v-model.trim="form.invoiceCode" maxlength="50" />
      </label>
      <label>
        发票号码
        <input v-model.trim="form.invoiceNo" maxlength="50" />
      </label>
      <label>
        开票日期
        <input v-model="form.invoiceDate" type="date" required />
      </label>
      <label>
        会计期间
        <input v-model="form.periodMonthInput" type="month" required />
      </label>

      <label>
        含税金额
        <input
          v-model.trim="form.amountGross"
          inputmode="decimal"
          placeholder="0.00"
          required
          :disabled="form.kind === 'RED'"
        />
      </label>
      <label>
        税额
        <input
          v-model.trim="form.amountTax"
          inputmode="decimal"
          placeholder="0.00"
          required
          :disabled="form.kind === 'RED'"
        />
      </label>
      <label>
        不含税金额
        <input
          v-model.trim="form.amountNet"
          inputmode="decimal"
          placeholder="0.00"
          required
          :disabled="form.kind === 'RED'"
        />
      </label>
      <div v-if="!redAmountsHidden" class="amount-check">
        <span>金额勾稽</span>
        <strong :class="{ invalid: !amountEquationValid }">
          {{ amountEquationValid ? '含税 = 不含税 + 税额' : '含税金额与税额、不含税金额不一致' }}
        </strong>
      </div>
      <div v-else class="amount-check">
        <span>红字金额</span>
        <strong>{{ HIDDEN_AMOUNTS_LABEL }}</strong>
        <span class="form-note">金额与完整项目分配由原发票生成，保存时仅提交红字发票身份和日期。</span>
      </div>

      <div class="span-2">
        <div class="section-heading">
          <div>
            <h3>项目收入分配</h3>
            <p class="muted">
              项目只能来自所选收入合同；所有项目分配合计必须与该发票不含税金额完全一致。
            </p>
          </div>
          <button
            class="button ghost-dark compact"
            type="button"
            :disabled="!selectedContract || form.kind === 'RED'"
            @click="addAllocation"
          >
            添加项目
          </button>
        </div>

        <p v-if="!selectedContract" class="alert warning">请先选择收入合同并加载项目计划。</p>
        <div v-else class="allocation-editor">
          <div
            v-for="(row, index) in form.allocations"
            :key="row.key"
            class="allocation-row amount-allocation-row"
          >
            <select v-model="row.projectId" :disabled="form.kind === 'RED'">
              <option value="">请选择项目</option>
              <option
                v-for="project in availableProjects(index)"
                :key="project.projectId"
                :value="String(project.projectId)"
              >
                {{ project.projectCode }} · {{ project.projectName }}
              </option>
            </select>
            <input
              v-model.trim="row.allocatedNetAmount"
              inputmode="decimal"
              placeholder="分配不含税金额"
              :disabled="form.kind === 'RED'"
            />
            <button
              v-if="form.kind === 'NORMAL'"
              class="button ghost-dark compact"
              type="button"
              @click="removeAllocation(index)"
            >
              移除
            </button>
          </div>

          <div class="allocation-total">
            <span>分配合计</span>
            <strong>¥ {{ formatCents(allocationTotalCents) }}</strong>
            <span>发票不含税金额</span>
            <strong>¥ {{ netAmountText }}</strong>
            <span>差异</span>
            <strong :class="{ invalid: allocationDifferenceCents !== 0n }">
              {{ formatCents(allocationDifferenceCents) }}
            </strong>
          </div>
        </div>
      </div>

      <div class="span-2 form-actions">
        <RouterLink class="button ghost-dark" to="/business/revenue">取消</RouterLink>
        <button class="button primary" type="submit" :disabled="saving">
          {{ saving ? '正在提交…' : form.kind === 'RED' ? '创建并确认红字发票' : '保存草稿' }}
        </button>
      </div>
    </form>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiClientError, api } from '@/api/http'
import {
  HIDDEN_AMOUNTS_LABEL,
  INVOICE_KIND_LABELS,
  allocationCents,
  formatCents,
  invoiceAmounts,
  invoiceAllocationProject,
  parseCents
} from '@/invoice/labels'
import type {
  Contract,
  ContractDetail,
  ContractProjectAllocation,
  Invoice,
  InvoiceKind,
  MoneyView,
  PageResponse
} from '@/types'

interface AllocationRow {
  key: number
  projectId: string
  allocatedNetAmount: string
}

const route = useRoute()
const router = useRouter()
const invoiceId = route.name === 'invoice-edit' ? Number(route.params.id) : null
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const contracts = ref<Contract[]>([])
const originalInvoices = ref<Invoice[]>([])
const selectedContract = ref<ContractDetail | null>(null)
const originalAmountsHidden = ref(false)
let allocationKey = 0

const form = ref({
  kind: 'NORMAL' as InvoiceKind,
  contractId: '',
  originalInvoiceId: '',
  invoiceCode: '',
  invoiceNo: '',
  invoiceDate: localDate(),
  periodMonthInput: localMonth(),
  amountGross: '',
  amountTax: '0.00',
  amountNet: '',
  allocations: [] as AllocationRow[],
  version: 0
})

const amountEquationValid = computed(() => {
  const gross = parseCents(form.value.amountGross)
  const tax = parseCents(form.value.amountTax)
  const net = parseCents(form.value.amountNet)
  return gross !== null && tax !== null && net !== null && gross === tax + net
})

const allocationTotalCents = computed(() => (
  allocationCents(form.value.allocations) ?? 0n
))

const allocationDifferenceCents = computed(() => {
  const net = parseCents(form.value.amountNet)
  return allocationTotalCents.value - (net ?? 0n)
})

const netAmountText = computed(() => {
  const net = parseCents(form.value.amountNet)
  return net === null ? '金额格式错误' : formatCents(net)
})

const redAmountsHidden = computed(() => (
  form.value.kind === 'RED' && originalAmountsHidden.value
))

onMounted(async () => {
  try {
    const contractPagePromise = api<PageResponse<Contract>>(
      '/api/contracts?type=INCOME&status=ACTIVE&size=200'
    )
    const originalPagePromise = api<PageResponse<Invoice>>(
      '/api/invoices?kind=NORMAL&status=CONFIRMED&size=200'
    )
    const invoicePromise = invoiceId ? api<Invoice>(`/api/invoices/${invoiceId}`) : null

    const [contractPage, originalPage, invoice] = await Promise.all([
      contractPagePromise,
      originalPagePromise,
      invoicePromise
    ])
    contracts.value = contractPage.items
    originalInvoices.value = originalPage.items

    if (invoice) {
      if (invoice.kind === 'RED') {
        error.value = '红字发票创建后立即确认，不能编辑。'
        return
      }
      const contract = invoice.contract as Partial<Contract>
      if (contract.id && !contracts.value.some((item) => item.id === contract.id)) {
        contracts.value.unshift({
          id: contract.id,
          code: contract.code ?? '',
          name: contract.name ?? '',
          contractType: 'INCOME',
          externalContractNo: null,
          counterparty: contract.counterparty ?? { id: 0, code: '', name: '' },
          department: contract.department ?? { id: 0, code: '', name: '' },
          status: contract.status ?? 'ACTIVE',
          baseAmount: contract.baseAmount ?? zeroAmounts(),
          currentAmount: contract.currentAmount ?? zeroAmounts(),
          signDate: null,
          startDate: null,
          endDate: null,
          approvedBy: null,
          approvedAt: null,
          version: contract.version ?? 1,
          createdAt: contract.createdAt ?? '',
          projectAllocations: contract.projectAllocations ?? []
        })
      }
      applyInvoice(invoice)
    } else {
      const contractId = route.query.contractId ? String(route.query.contractId) : ''
      if (contractId && contracts.value.some((contract) => String(contract.id) === contractId)) {
        form.value.contractId = contractId
        await loadContract()
      }
    }
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    loading.value = false
  }
})

async function loadContract() {
  if (!form.value.contractId) {
    selectedContract.value = null
    form.value.allocations = []
    return
  }
  const detail = await api<ContractDetail>(`/api/contracts/${form.value.contractId}`)
  selectedContract.value = detail
  const currentAmounts = new Map(
    form.value.allocations.map((row) => [row.projectId, row.allocatedNetAmount])
  )
  form.value.allocations = detail.contract.projectAllocations.map((project) => ({
    key: ++allocationKey,
    projectId: String(project.projectId),
    allocatedNetAmount: currentAmounts.get(String(project.projectId)) ?? ''
  }))
}

async function onContractChange() {
  error.value = ''
  await loadContract()
}

function onKindChange() {
  error.value = ''
  originalAmountsHidden.value = false
  form.value.originalInvoiceId = ''
  form.value.contractId = ''
  form.value.invoiceCode = ''
  form.value.invoiceNo = ''
  form.value.invoiceDate = localDate()
  form.value.periodMonthInput = localMonth()
  form.value.amountGross = ''
  form.value.amountTax = '0.00'
  form.value.amountNet = ''
  form.value.allocations = []
  selectedContract.value = null
}

async function onOriginalChange() {
  if (!form.value.originalInvoiceId) return
  error.value = ''
  try {
    const selected = originalInvoices.value.find(
      (invoice) => String(invoice.id) === form.value.originalInvoiceId
    )
    const original = selected?.allocations?.length
      ? selected
      : await api<Invoice>(`/api/invoices/${form.value.originalInvoiceId}`)
    if (!original) return
    const contract = original.contract
    form.value.contractId = String(contract.id)
    await loadContract()
    form.value.kind = 'RED'
    form.value.invoiceCode = ''
    form.value.invoiceNo = ''
    form.value.invoiceDate = original.invoiceDate ?? localDate()
    form.value.periodMonthInput = (original.periodMonth ?? localMonth()).slice(0, 7)
    const amounts = invoiceAmounts(original)
    originalAmountsHidden.value = amounts === null
    form.value.amountGross = amounts ? negativeAmount(amounts.gross) : ''
    form.value.amountTax = amounts ? negativeAmount(amounts.tax) : ''
    form.value.amountNet = amounts ? negativeAmount(amounts.net) : ''
    form.value.allocations = original.allocations.map((allocation) => ({
      key: ++allocationKey,
      projectId: String(invoiceAllocationProject(allocation).id),
      allocatedNetAmount: negativeAmount(allocation.allocatedNetAmount)
    }))
  } catch (reason) {
    error.value = messageOf(reason)
  }
}

function applyInvoice(invoice: Invoice) {
  const amounts = invoiceAmounts(invoice)
  originalAmountsHidden.value = amounts === null
  form.value = {
    kind: invoice.kind,
    contractId: String(invoice.contract.id),
    originalInvoiceId: invoice.originalInvoice ? String(invoice.originalInvoice.id) : '',
    invoiceCode: invoice.invoiceCode ?? '',
    invoiceNo: invoice.invoiceNo ?? '',
    invoiceDate: invoice.invoiceDate ?? '',
    periodMonthInput: (invoice.periodMonth ?? invoice.invoiceDate ?? localMonth()).slice(0, 7),
    amountGross: amounts?.gross ?? '',
    amountTax: amounts?.tax ?? '',
    amountNet: amounts?.net ?? '',
    allocations: invoice.allocations.map((allocation) => ({
      key: ++allocationKey,
      projectId: String(invoiceAllocationProject(allocation).id),
      allocatedNetAmount: allocation.allocatedNetAmount
    })),
    version: invoice.version
  }
  void loadContract()
}

function addAllocation() {
  form.value.allocations.push({
    key: ++allocationKey,
    projectId: '',
    allocatedNetAmount: ''
  })
}

function removeAllocation(index: number) {
  form.value.allocations.splice(index, 1)
}

function availableProjects(index: number): ContractProjectAllocation[] {
  const selectedElsewhere = new Set(
    form.value.allocations
      .filter((_, rowIndex) => rowIndex !== index)
      .map((row) => row.projectId)
      .filter(Boolean)
  )
  return selectedContract.value?.contract.projectAllocations.filter(
    (project) => !selectedElsewhere.has(String(project.projectId))
  ) ?? []
}

async function submit() {
  error.value = ''
  const validation = validateForm()
  if (validation) {
    error.value = validation
    return
  }

  saving.value = true
  try {
    if (!invoiceId && form.value.kind === 'RED') {
      const response = await api<Invoice | { invoice: Invoice }>(
        `/api/invoices/${form.value.originalInvoiceId}/red`,
        {
          method: 'POST',
          body: JSON.stringify({
            invoiceCode: form.value.invoiceCode || null,
            invoiceNo: form.value.invoiceNo || null,
            invoiceDate: form.value.invoiceDate,
            periodMonth: `${form.value.periodMonthInput}-01`
          })
        }
      )
      const saved = 'invoice' in response ? response.invoice : response
      await router.push({ name: 'invoice-detail', params: { id: saved.id } })
      return
    }

    const payload = {
      contractId: Number(form.value.contractId),
      invoiceCode: form.value.invoiceCode,
      invoiceNo: form.value.invoiceNo,
      invoiceDate: form.value.invoiceDate,
      periodMonth: `${form.value.periodMonthInput}-01`,
      amountGross: form.value.amountGross,
      amountTax: form.value.amountTax,
      amountNet: form.value.amountNet,
      allocations: form.value.allocations.map((row) => ({
        projectId: Number(row.projectId),
        allocatedNetAmount: row.allocatedNetAmount
      })),
      ...(invoiceId ? { version: form.value.version } : {})
    }
    const response = await api<Invoice | { invoice: Invoice }>(
      invoiceId ? `/api/invoices/${invoiceId}` : '/api/invoices',
      {
        method: invoiceId ? 'PUT' : 'POST',
        body: JSON.stringify(payload)
      }
    )
    const saved = 'invoice' in response ? response.invoice : response
    await router.push({ name: 'invoice-detail', params: { id: saved.id } })
  } catch (reason) {
    error.value = messageOf(reason)
  } finally {
    saving.value = false
  }
}

function validateForm() {
  if (form.value.kind === 'RED' && !form.value.originalInvoiceId) {
    return '红字发票必须关联原普通发票。'
  }
  if (
    form.value.kind === 'RED'
    && Boolean(form.value.invoiceCode.trim()) !== Boolean(form.value.invoiceNo.trim())
  ) {
    return '红字发票代码和号码必须同时填写，或同时留空。'
  }
  if (!form.value.invoiceDate) return '请选择开票日期。'
  if (!form.value.periodMonthInput) return '请选择会计期间。'
  if (form.value.kind === 'RED') return ''

  if (!form.value.contractId) return '请选择收入合同。'
  if (!form.value.invoiceCode.trim()) return '请填写发票代码。'
  if (!form.value.invoiceNo.trim()) return '请填写发票号码。'
  if (!amountEquationValid.value) return '含税金额、税额和不含税金额不一致。'
  const net = parseCents(form.value.amountNet)
  if (net === null || net === 0n) return '不含税金额必须是有效非零金额。'
  if (net < 0n) return '普通发票的不含税金额必须为正数。'
  if (form.value.allocations.length === 0) return '请至少分配一个项目。'
  const projectIds = new Set<string>()
  for (const row of form.value.allocations) {
    if (!row.projectId) return '存在未选择项目的分配行。'
    if (projectIds.has(row.projectId)) return '同一项目不能重复分配。'
    projectIds.add(row.projectId)
    const allocation = parseCents(row.allocatedNetAmount)
    if (allocation === null || allocation === 0n) return '每个项目都必须填写有效非零金额。'
    if (allocation < 0n) return '普通发票的项目分配金额必须为正数。'
  }
  if (allocationDifferenceCents.value !== 0n) {
    return `项目分配合计与不含税金额相差 ¥ ${formatCents(allocationDifferenceCents.value)}。`
  }
  return ''
}

function invoiceNumber(invoice: Invoice) {
  return invoice.invoiceNo || invoice.code || `发票 #${invoice.id}`
}

function contractName(invoice: Invoice) {
  return invoice.contract.name || invoice.contract.code || '—'
}

function originalInvoiceNetText(invoice: Invoice) {
  const amounts = invoiceAmounts(invoice)
  return amounts ? `¥ ${formatMoney(amounts.net)}` : HIDDEN_AMOUNTS_LABEL
}

function negativeAmount(value: string) {
  const cents = parseCents(value)
  if (cents === null) return value.startsWith('-') ? value : `-${value}`
  return formatCents(cents < 0n ? cents : -cents)
}

function absoluteAmount(value: string) {
  const cents = parseCents(value)
  return cents === null ? value.replace(/^-/, '') : formatCents(cents < 0n ? -cents : cents)
}

function formatMoney(value: string) {
  return Number(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
}

function zeroAmounts(): MoneyView {
  return { gross: '0.00', tax: '0.00', net: '0.00' }
}

function localDate() {
  return new Date().toLocaleDateString('sv-SE')
}

function localMonth() {
  return localDate().slice(0, 7)
}

function messageOf(reason: unknown) {
  return reason instanceof ApiClientError ? reason.message : '操作失败，请稍后重试'
}
</script>
