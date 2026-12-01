import type { Invoice, InvoiceAllocation, InvoiceKind, InvoiceStatus, MoneyView } from '@/types'

export const INVOICE_KIND_LABELS: Record<InvoiceKind, string> = {
  NORMAL: '普通发票',
  RED: '红字发票'
}

export const INVOICE_STATUS_LABELS: Record<InvoiceStatus, string> = {
  DRAFT: '草稿',
  CONFIRMED: '已确认',
  VOID: '已作废'
}

export const HIDDEN_AMOUNTS_LABEL = '按部门权限隐藏'

export function parseCents(value: string | null | undefined): bigint | null {
  const normalized = (value ?? '').trim()
  if (!/^-?\d+(?:\.\d{1,2})?$/.test(normalized)) {
    return null
  }
  const negative = normalized.startsWith('-')
  const unsigned = negative ? normalized.slice(1) : normalized
  const [whole, fraction = ''] = unsigned.split('.')
  const cents = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'))
  return negative ? -cents : cents
}

export function formatCents(cents: bigint): string {
  const negative = cents < 0n
  const absolute = negative ? -cents : cents
  const whole = absolute / 100n
  const fraction = (absolute % 100n).toString().padStart(2, '0')
  return `${negative ? '-' : ''}${whole}.${fraction}`
}

export function allocationCents(allocations: Array<{ allocatedNetAmount: string }>): bigint | null {
  let total = 0n
  for (const allocation of allocations) {
    const cents = parseCents(allocation.allocatedNetAmount)
    if (cents === null) {
      return null
    }
    total += cents
  }
  return total
}

export function invoiceAllocationProject(allocation: InvoiceAllocation) {
  return allocation.project ?? {
    id: allocation.projectId ?? 0,
    code: allocation.projectCode ?? '',
    name: allocation.projectName ?? '未知项目'
  }
}

export function invoiceAmounts(
  invoice: Pick<Invoice, 'amounts' | 'amountsVisible' | 'amountGross' | 'amountTax' | 'amountNet'>
): MoneyView | null {
  if (invoice.amountsVisible === false) {
    return null
  }
  if (invoice.amounts) {
    return invoice.amounts
  }
  if (
    invoice.amountGross != null
    && invoice.amountTax != null
    && invoice.amountNet != null
  ) {
    return {
      gross: invoice.amountGross,
      tax: invoice.amountTax,
      net: invoice.amountNet
    }
  }
  return null
}
