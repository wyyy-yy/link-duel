<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import { cancelMatch, currentRoom, healthCheck, joinMatch, leaderboard, type LeaderboardEntry } from '@/services/api'

const router = useRouter()
const session = useSessionStore()
const backendStatus = ref('正在检查服务…')
const matching = ref(false)
const rankings = ref<LeaderboardEntry[]>([])
let pollTimer: number | undefined

onMounted(async () => {
  if (!session.isAuthenticated) {
    await router.replace('/login')
    return
  }
  try {
    const health = await healthCheck()
    backendStatus.value = health.status === 'UP' ? '服务运行正常' : '服务不可用'
    rankings.value = await leaderboard()
  } catch {
    backendStatus.value = '服务不可用'
  }
})

onUnmounted(() => {
  if (pollTimer) window.clearInterval(pollTimer)
})

function startMatch() {
  matching.value = true
  void joinMatchFlow()
}

async function joinMatchFlow() {
  if (!session.token) return
  try {
    const result = await joinMatch(session.token)
    if (result.room) {
      await router.push(`/room/${result.room.roomId}`)
      return
    }
    pollTimer = window.setInterval(async () => {
      const current = await currentRoom(session.token)
      if (current.room) {
        if (pollTimer) window.clearInterval(pollTimer)
        matching.value = false
        await router.push(`/room/${current.room.roomId}`)
      }
    }, 1000)
  } catch (error) {
    matching.value = false
    window.alert(error instanceof Error ? error.message : '无法加入匹配队列')
  }
}

async function cancelMatching() {
  if (pollTimer) window.clearInterval(pollTimer)
  if (session.token) await cancelMatch(session.token)
  matching.value = false
}

async function signOut() {
  await session.signOut()
  await router.push('/login')
}
</script>

<template>
  <main class="page-shell">
    <header class="topbar">
      <div><p class="eyebrow">连连看对战</p><h1>游戏大厅</h1></div>
      <button class="ghost" @click="signOut">退出登录</button>
    </header>
    <section class="grid two-columns">
      <article class="card hero-card">
        <span class="status-dot" /> {{ backendStatus }}
        <h2>准备开始一对一对战吗？</h2>
        <p class="muted">双方将获得相同的 6×6 棋盘，服务器会验证每一步操作和比赛结果。</p>
        <button v-if="!matching" class="primary" @click="startMatch">开始匹配</button>
        <button v-else class="ghost" @click="cancelMatching">取消匹配</button>
      </article>
      <article class="card">
        <h3>当前玩家</h3>
        <p>{{ session.user?.displayName ?? '玩家' }}</p>
        <p class="muted">{{ session.user?.email }}</p>
        <div class="rating">{{ session.user?.rating ?? 0 }} <small>积分</small></div>
      </article>
      <article class="card leaderboard-card">
        <h3>排行榜</h3>
        <ol v-if="rankings.length" class="leaderboard-list">
          <li v-for="entry in rankings" :key="entry.userId"><span>{{ entry.displayName }}</span><strong>{{ entry.rating }}</strong></li>
        </ol>
        <p v-else class="muted">暂无排行榜数据。</p>
      </article>
    </section>
  </main>
</template>
