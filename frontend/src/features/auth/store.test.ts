import { beforeEach, describe, expect, it } from 'vitest'
import { useAuthStore } from './store'

describe('auth store', () => {
  beforeEach(() => useAuthStore.getState().clear())

  it('sets and clears the session', () => {
    const user = { id: 1, username: 'alice', displayName: 'Alice' }
    useAuthStore.getState().setSession('token', 'refresh', 900, 11, user)
    expect(useAuthStore.getState()).toMatchObject({
      token: 'token',
      refreshToken: 'refresh',
      sessionId: 11,
      user,
    })
    useAuthStore.getState().clear()
    expect(useAuthStore.getState()).toMatchObject({
      token: null,
      refreshToken: null,
      user: null,
    })
  })
})
