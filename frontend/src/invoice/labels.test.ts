import { describe, expect, it } from 'vitest'
import {
  HIDDEN_AMOUNTS_LABEL,
  INVOICE_KIND_LABELS,
  INVOICE_STATUS_LABELS,
  allocationCents,
  formatCents,
  invoiceAmounts,
  invoiceAllocationProject,
  parseCents
} from './labels'

describe('invoice labels and amounts', () => {
  it('covers every invoice kind and state', () => {
    expect(Object.keys(INVOICE_KIND_LABELS)).toEqual(['NORMAL', 'RED'])
    expect(Object.keys(INVOICE_STATUS_LABELS)).toEqual(['DRAFT', 'CONFIRMED', 'VOID'])
  })

  it('adds allocations with cent precision', () => {
    expect(parseCents('0.10')).toBe(10n)
    expect(parseCents('-123.4')).toBe(-12340n)
    expect(allocationCents([
      { allocatedNetAmount: '100.10' },
      { allocatedNetAmount: '-0.10' }
    ])).toBe(10000n)
  })

  it('formats validation differences without floating point drift', () => {
    expect(formatCents(-1n)).toBe('-0.01')
    expect(parseCents('1.001')).toBeNull()
  })

  it('accepts the backend flat project reference', () => {
    expect(invoiceAllocationProject({
      projectId: 7,
      projectCode: 'PRJ-7',
      projectName: '实施项目',
      allocatedNetAmount: '10.00'
    })).toEqual({ id: 7, code: 'PRJ-7', name: '实施项目' })
  })

  it('does not turn hidden invoice amounts into zero', () => {
    expect(invoiceAmounts({
      amountsVisible: false,
      amounts: { gross: '113.00', tax: '13.00', net: '100.00' }
    })).toBeNull()
    expect(HIDDEN_AMOUNTS_LABEL).toBe('按部门权限隐藏')
  })
})
