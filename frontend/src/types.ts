export interface DepartmentAccess {
  id: number
  code: string
  name: string
  primary: boolean
}

export interface BusinessAccess {
  role: BusinessRole
  departmentId: number | null
  departmentCode: string | null
  departmentName: string | null
}

export type BusinessRole =
  | 'BUSINESS_ENTRY'
  | 'DEPARTMENT_HEAD'
  | 'BUSINESS_ADMIN'
  | 'VIEWER'

export interface CurrentUser {
  id: number
  username: string
  displayName: string
  systemAdmin: boolean
  mustChangePassword: boolean
  departments: DepartmentAccess[]
  businessRoles: BusinessAccess[]
}

export interface Department {
  id: number
  code: string
  name: string
  active: boolean
  version: number
}

export interface UserSummary {
  id: number
  username: string
  displayName: string
  enabled: boolean
  systemAdmin: boolean
  mustChangePassword: boolean
  version: number
  departments: DepartmentAccess[]
  businessRoles: BusinessAccess[]
}
