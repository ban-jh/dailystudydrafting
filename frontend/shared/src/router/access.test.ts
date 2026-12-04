import { describe, expect, it } from 'vitest'
import { decideAccess } from './access'

describe('decideAccess', () => {
  it('공개 화면은 누구나 들어간다', () => {
    expect(decideAccess({ public: true }, null)).toBe('allow')
  })

  it('로그인하지 않으면 로그인 화면으로 보낸다', () => {
    expect(decideAccess({ roles: ['STUDENT'] }, null)).toBe('login')
  })

  it('역할이 맞지 않으면 403', () => {
    expect(decideAccess({ roles: ['STUDENT'] }, 'PARENT')).toBe('forbidden')
  })

  it('역할 제한이 없으면 로그인한 사용자는 들어간다', () => {
    expect(decideAccess({}, 'PARENT')).toBe('allow')
  })
})
