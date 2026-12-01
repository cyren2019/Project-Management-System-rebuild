import type { ProjectStatus } from '@/types'

export const PROJECT_STATUS_LABELS: Record<ProjectStatus, string> = {
  DRAFT: '草稿',
  IN_PROGRESS: '执行中',
  COMPLETED: '已完成',
  TERMINATED: '已终止',
  ARCHIVED: '已归档'
}

export function nextProjectStatuses(status: ProjectStatus): ProjectStatus[] {
  switch (status) {
    case 'DRAFT':
      return ['IN_PROGRESS']
    case 'IN_PROGRESS':
      return ['COMPLETED', 'TERMINATED']
    case 'COMPLETED':
    case 'TERMINATED':
      return ['ARCHIVED']
    case 'ARCHIVED':
      return []
  }
}

export const PARTY_TYPE_LABELS = {
  CUSTOMER: '客户',
  SUPPLIER: '供应商',
  BOTH: '客户与供应商'
} as const
