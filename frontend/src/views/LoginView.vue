<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'

const router = useRouter()
const session = useSessionStore()
const email = ref('player_a@example.com')
const password = ref('Test123456!')
const errorMessage = ref('')
const loading = ref(false)

async function submit() {
  errorMessage.value = ''
  loading.value = true
  try {
    await session.signIn(email.value, password.value)
    await router.push('/lobby')
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="page-shell centered">
    <section class="card auth-card">
      <p class="eyebrow">连连看对战</p>
      <h1>在线连连看对战</h1>
      <p class="muted">登录后即可与其他玩家进行实时对战。</p>
      <form class="stack" @submit.prevent="submit">
        <label>邮箱<input v-model="email" type="email" autocomplete="username" required /></label>
        <label>密码<input v-model="password" type="password" autocomplete="current-password" required /></label>
        <p v-if="errorMessage" class="error">{{ errorMessage }}</p>
        <button class="primary" :disabled="loading">{{ loading ? '登录中…' : '登录' }}</button>
      </form>
    </section>
  </main>
</template>
