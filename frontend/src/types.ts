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

export type CounterpartyType = 'CUSTOMER' | 'SUPPLIER' | 'BOTH'
export type CounterpartyStatus = 'ACTIVE' | 'INACTIVE'
export type ProjectStatus =
  | 'DRAFT'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'TERMINATED'
  | 'ARCHIVED'

export interface Counterparty {
  id: number
  code: string
  name: string
  partyType: CounterpartyType
  taxNumber: string | null
  contactName: string | null
  phone: string | null
  status: CounterpartyStatus
  version: number
  createdAt: string
}

export interface PageResponse<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export interface ProjectType {
  code: string
  name: string
  active: boolean
  sortOrder: number
  version: number
}

export interface Project {
  id: number
  code: string
  name: string
  description: string | null
  department: {
    id: number
    code: string
    name: string
  }
  owner: {
    id: number
    displayName: string
  }
  type: {
    code: string
    name: string
  }
  status: ProjectStatus
  plannedStartDate: string
  plannedEndDate: string
  actualEndDate: string | null
  version: number
  createdAt: string
}

export interface UserOption {
  id: number
  displayName: string
  username: string
}

export interface ProjectDepartmentHistory {
  id: number
  fromDepartment: Project['department']
  toDepartment: Project['department']
  effectiveDate: string
  reason: string
  changedById: number
  changedByName: string
  changedAt: string
}

export type ContractType = 'INCOME' | 'OUTSOURCING' | 'PROCUREMENT'
export type ContractStatus = 'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'TERMINATED' | 'VOID'
export type ContractChangeStatus = 'DRAFT' | 'APPROVED' | 'REJECTED'

export interface MoneyView {
  gross: string
  tax: string
  net: string
}

export interface ContractProjectAllocation {
  projectId: number
  projectCode: string
  projectName: string
  allocationRatio: string
}

export interface Contract {
  id: number
  code: string
  externalContractNo: string | null
  name: string
  contractType: ContractType
  counterparty: {
    id: number
    code: string
    name: string
  }
  department: {
    id: number
    code: string
    name: string
  }
  status: ContractStatus
  baseAmount: MoneyView
  currentAmount: MoneyView
  signDate: string | null
  startDate: string | null
  endDate: string | null
  approvedBy: {
    id: number
    displayName: string
  } | null
  approvedAt: string | null
  version: number
  createdAt: string
  projectAllocations: ContractProjectAllocation[]
}

export interface ContractChange {
  id: number
  changeNo: string
  amountGrossDelta: string
  amountTaxDelta: string
  amountNetDelta: string
  reason: string
  status: ContractChangeStatus
  approvedByName: string | null
  approvedAt: string | null
  rejectedByName: string | null
  rejectedAt: string | null
  rejectionReason: string | null
  version: number
  createdAt: string
  projectAllocations: ContractProjectAllocation[]
}

export interface ContractDetail {
  contract: Contract
  changes: ContractChange[]
}

export type InvoiceKind = 'NORMAL' | 'RED'
export type InvoiceStatus = 'DRAFT' | 'CONFIRMED' | 'VOID'

export interface InvoicePartyReference {
  id: number
  code: string
  name: string
}

export interface InvoiceDepartmentReference {
  id: number
  code: string
  name: string
}

export interface InvoiceAllocation {
  id?: number
  project?: {
    id: number
    code: string
    name: string
  }
  projectId?: number
  projectCode?: string
  projectName?: string
  accountingDepartment?: InvoiceDepartmentReference | null
  allocatedNetAmount: string
}

export interface InvoiceReference {
  id: number
  code?: string | null
  name?: string | null
  invoiceCode?: string | null
  invoiceNo?: string | null
  type?: ContractType | null
  status?: ContractStatus | null
  department?: InvoiceDepartmentReference | null
  counterparty?: InvoicePartyReference | null
}

export interface Invoice {
  id: number
  code?: string | null
  invoiceCode?: string | null
  invoiceNo?: string | null
  kind: InvoiceKind
  status: InvoiceStatus
  contract: Contract | InvoiceReference
  originalInvoice?: InvoiceReference | null
  invoiceDate?: string | null
  periodMonth?: string | null
  amountsVisible?: boolean
  amounts?: MoneyView | null
  amountGross?: string
  amountTax?: string
  amountNet?: string
  allocations: InvoiceAllocation[]
  confirmedBy?: {
    id: number
    displayName: string
  } | null
  confirmedAt?: string | null
  voidedBy?: {
    id: number
    displayName: string
  } | null
  voidReason?: string | null
  voidedByName?: string | null
  voidedAt?: string | null
  version: number
  createdAt?: string | null
  updatedAt?: string | null
}
