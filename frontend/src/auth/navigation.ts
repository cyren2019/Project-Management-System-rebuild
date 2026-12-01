import type { CurrentUser } from '@/types'

export interface NavigationItem {
  name: string
  label: string
  to: string
  enabled: boolean
}

const BUSINESS_ITEMS: NavigationItem[] = [
  { name: 'projects', label: '项目', to: '/business/projects', enabled: false },
  { name: 'contracts', label: '合同', to: '/business/contracts', enabled: false },
  { name: 'revenue', label: '收入回款', to: '/business/revenue', enabled: false },
  { name: 'costs', label: '成本费用', to: '/business/costs', enabled: false },
  { name: 'accounting', label: '月度核算', to: '/business/accounting', enabled: false },
  { name: 'analysis', label: '经营分析', to: '/business/analysis', enabled: false }
]

export function navigationFor(user: CurrentUser | null): NavigationItem[] {
  if (!user) {
    return []
  }
  const items: NavigationItem[] = [
    {
      name: 'dashboard',
      label: '经营驾驶舱',
      to: '/dashboard',
      enabled: user.systemAdmin || user.businessRoles.length > 0
    }
  ]
  if (user.businessRoles.length > 0) {
    items.push(...BUSINESS_ITEMS)
  }
  if (user.systemAdmin || user.businessRoles.some((role) => role.role === 'BUSINESS_ADMIN')) {
    items.push({
      name: 'departments',
      label: '部门管理',
      to: '/admin/departments',
      enabled: true
    })
  }
  if (user.systemAdmin) {
    items.push({
      name: 'users',
      label: '用户与权限',
      to: '/admin/users',
      enabled: true
    })
  }
  return items
}
