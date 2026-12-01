import type { ContractChangeStatus, ContractStatus, ContractType } from '@/types'

export const CONTRACT_TYPE_LABELS: Record<ContractType, string> = {
  INCOME: '收入合同',
  OUTSOURCING: '外委合同',
  PROCUREMENT: '采购合同'
}

export const CONTRACT_STATUS_LABELS: Record<ContractStatus, string> = {
  DRAFT: '草稿',
  ACTIVE: '生效',
  COMPLETED: '完成',
  TERMINATED: '终止',
  VOID: '作废'
}

export const CONTRACT_CHANGE_STATUS_LABELS: Record<ContractChangeStatus, string> = {
  DRAFT: '待审批',
  APPROVED: '已批准',
  REJECTED: '已拒绝'
}
