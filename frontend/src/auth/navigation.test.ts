import { describe, expect, it } from 'vitest'
import { navigationFor } from './navigation'
import type { CurrentUser } from '@/types'

function user(patch: Partial<CurrentUser>): CurrentUser {
  return {
    id: 1,
    username: 'tester',
    displayName: '测试用户',
    systemAdmin: false,
    mustChangePassword: false,
    departments: [],
    businessRoles: [],
    ...patch
  }
}

describe('navigationFor', () => {
  it('does not expose business modules to a system administrator without business roles', () => {
    const items = navigationFor(user({ systemAdmin: true }))
    expect(items.map((item) => item.name)).toEqual(['dashboard', 'departments', 'users'])
    expect(items.find((item) => item.name === 'dashboard')?.enabled).toBe(true)
  })

  it('shows the operating modules to a department role but not user administration', () => {
    const items = navigationFor(user({
      businessRoles: [{
        role: 'BUSINESS_ENTRY',
        departmentId: 10,
        departmentCode: 'RD',
        departmentName: '研发部'
      }]
    }))
    expect(items.map((item) => item.name)).toContain('accounting')
    expect(items.find((item) => item.name === 'contracts')?.enabled).toBe(true)
    expect(items.map((item) => item.name)).not.toContain('users')
  })
})
