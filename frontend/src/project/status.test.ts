import { describe, expect, it } from 'vitest'
import { nextProjectStatuses } from './status'

describe('nextProjectStatuses', () => {
  it('enforces the project lifecycle', () => {
    expect(nextProjectStatuses('DRAFT')).toEqual(['IN_PROGRESS'])
    expect(nextProjectStatuses('IN_PROGRESS')).toEqual(['COMPLETED', 'TERMINATED'])
    expect(nextProjectStatuses('COMPLETED')).toEqual(['ARCHIVED'])
    expect(nextProjectStatuses('ARCHIVED')).toEqual([])
  })
})
