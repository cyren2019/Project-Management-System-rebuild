import { describe, expect, it } from 'vitest'
import {
  CONTRACT_CHANGE_STATUS_LABELS,
  CONTRACT_STATUS_LABELS,
  CONTRACT_TYPE_LABELS
} from './labels'

describe('contract labels', () => {
  it('covers every contract type and status', () => {
    expect(Object.keys(CONTRACT_TYPE_LABELS)).toEqual(['INCOME', 'OUTSOURCING', 'PROCUREMENT'])
    expect(Object.keys(CONTRACT_STATUS_LABELS)).toHaveLength(5)
    expect(Object.keys(CONTRACT_CHANGE_STATUS_LABELS)).toHaveLength(3)
  })
})
