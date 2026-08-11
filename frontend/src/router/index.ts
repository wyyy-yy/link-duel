import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('@/views/LoginView.vue') },
    { path: '/lobby', component: () => import('@/views/LobbyView.vue'), meta: { requiresAuth: true } },
    { path: '/room/:roomId', component: () => import('@/views/RoomView.vue'), meta: { requiresAuth: true } },
  ],
})

router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth) return true
  const { useSessionStore } = await import('@/stores/session')
  const session = useSessionStore()
  if (!session.isAuthenticated) return '/login'
  if (!session.user) await session.hydrate()
  return session.isAuthenticated ? true : '/login'
})

export default router
