import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { currentUser, login, logout, type LoginResponse } from '@/services/api'

export const useSessionStore = defineStore('session', () => {
  const token = ref(localStorage.getItem('link-duel-token') ?? '')
  const user = ref<LoginResponse['user'] | null>(null)
  const isAuthenticated = computed(() => token.value.length > 0)

  async function signIn(email: string, password: string) {
    const result = await login(email, password)
    token.value = result.token
    user.value = result.user
    localStorage.setItem('link-duel-token', result.token)
  }

  async function hydrate() {
    if (!token.value) return false
    try {
      user.value = await currentUser(token.value)
      return true
    } catch {
      signOut()
      return false
    }
  }

  async function signOut() {
    const currentToken = token.value
    token.value = ''
    user.value = null
    localStorage.removeItem('link-duel-token')
    if (currentToken) {
      try { await logout(currentToken) } catch { /* local sign-out still succeeds */ }
    }
  }

  return { token, user, isAuthenticated, signIn, hydrate, signOut }
})
