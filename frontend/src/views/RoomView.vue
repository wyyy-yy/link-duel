<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { currentRoom, eliminate, recoverGame, leaveCurrentRoom, type GameSnapshot, type Position, type RoomState } from '@/services/api'
import { useSessionStore } from '@/stores/session'
import { GameSocket, type GameEvent } from '@/services/websocket'

const router = useRouter()
const session = useSessionStore()
const room = ref<RoomState | null>(null)
const game = ref<GameSnapshot | null>(null)
const selected = ref<Position[]>([])
const message = ref('请选择两个相同的方块')
const busy = ref(false)
const connectionState = ref<'connecting' | 'open' | 'closed'>('connecting')
const socket = new GameSocket()
const opponent = computed(() => {
  if (!room.value || !session.user) return null
  return room.value.playerA.id === session.user.id ? room.value.playerB : room.value.playerA
})
const resultLabel = computed(() => {
  if (!game.value || game.value.status !== 'FINISHED') return '对战进行中'
  return game.value.winnerId === session.user?.id ? '胜利！' : '失败'
})

onMounted(async () => {
  if (!session.token) return
  room.value = (await currentRoom(session.token)).room
  if (!room.value) return
  await recoverBoard()
  socket.connect(handleEvent, async (state) => {
    connectionState.value = state
    if (state === 'open') await recoverBoard()
  }, session.token)
})

onBeforeUnmount(() => socket.close())

async function recoverBoard(forceMessage = false) {
  if (!session.token) return
  busy.value = true
  selected.value = []
  try {
    const result = await recoverGame(session.token)
    game.value = result.snapshot
    if (result.reshuffled || forceMessage) message.value = '暂无可消除组合，棋盘已自动重排'
  } finally {
    busy.value = false
  }
}

function isSelected(row: number, col: number) {
  return selected.value.some(position => position.row === row && position.col === col)
}

async function selectCell(index: number) {
  if (!game.value || busy.value || game.value.status !== 'PLAYING' || !game.value.board[index]) return
  const position = { row: Math.floor(index / game.value.boardSize), col: index % game.value.boardSize }
  if (isSelected(position.row, position.col)) {
    selected.value = selected.value.filter(item => item.row !== position.row || item.col !== position.col)
    return
  }
  selected.value.push(position)
  if (selected.value.length < 2) return
  const [first, second] = selected.value
  const firstValue = game.value.board[first.row * game.value.boardSize + first.col]
  const secondValue = game.value.board[second.row * game.value.boardSize + second.col]
  if (firstValue !== secondValue) {
    message.value = '请选择两个相同的方块'
    selected.value = []
    return
  }
  busy.value = true
  try {
    const result = await eliminate(session.token, game.value.matchId, game.value.boardVersion, first, second)
    game.value = result.snapshot
    message.value = result.snapshot.status === 'FINISHED'
      ? '你已清空棋盘。'
      : result.reshuffled
        ? '暂无可消除组合，棋盘已自动重排'
        : `消除成功（路径经过 ${result.path.length} 个点）`
  } catch (error) {
    message.value = error instanceof Error ? error.message : '消除失败'
    try { await recoverBoard() } catch { /* retain current view */ }
  } finally {
    selected.value = []
    busy.value = false
  }
}

function handleEvent(event: GameEvent) {
  if (!game.value || event.matchId !== game.value.matchId) return
  if (event.type === 'BOARD_RESHUFFLED') {
    if (event.actorId === session.user?.id) void recoverBoard(true)
    return
  }
  if (event.type !== 'ELIMINATION_ACCEPTED') return
  if (event.actorId !== session.user?.id) {
    if (typeof event.score === 'number') game.value.opponentScore = event.score
    if (typeof event.remaining === 'number') game.value.opponentRemaining = event.remaining
    if (typeof event.eliminatedPairs === 'number') game.value.opponentEliminatedPairs = event.eliminatedPairs
    if (event.status === 'FINISHED') {
      game.value.status = 'FINISHED'
      game.value.winnerId = event.winnerId ?? null
    }
    message.value = `${opponent.value?.displayName ?? '对手'}完成了一次操作`
  }
}

async function backToLobby() {
  if (game.value?.status === 'FINISHED' && session.token) await leaveCurrentRoom(session.token)
  await router.push('/lobby')
}
</script>

<template>
  <main class="page-shell">
    <header class="topbar">
      <div><p class="eyebrow">对战房间</p><h1>{{ resultLabel }}</h1></div>
      <button class="ghost" @click="backToLobby">返回大厅</button>
    </header>
    <section v-if="room && game" class="game-layout">
      <article class="card hero-card">
        <div class="scorebar"><span>我的得分 <strong>{{ game.score }}</strong></span><span>进度 <strong>{{ game.eliminatedPairs }}/{{ game.totalPairs }}</strong></span><span>剩余 <strong>{{ game.remaining }}</strong></span></div>
        <div class="game-board" :style="{ gridTemplateColumns: `repeat(${game.boardSize}, 1fr)` }">
          <button v-for="(symbol, index) in game.board" :key="index" class="game-cell" :class="{ empty: !symbol, selected: isSelected(Math.floor(index / game.boardSize), index % game.boardSize) }" :disabled="!symbol || busy || game.status !== 'PLAYING'" @click="selectCell(index)">{{ symbol }}</button>
        </div>
        <p class="game-message">{{ message }}</p>
      </article>
      <aside class="card opponent-panel">
        <p class="eyebrow">对手</p>
        <h3>{{ opponent?.displayName ?? '对手' }}</h3>
        <p class="muted">{{ opponent?.email }}</p>
        <div class="rating">{{ game.opponentScore }}<small> 分</small></div>
        <p class="muted">进度 {{ game.opponentEliminatedPairs }}/{{ game.totalPairs }} 对</p>
        <p class="muted">剩余 {{ game.opponentRemaining }}</p>
        <p class="connection">{{ connectionState === 'open' ? '● 已连接' : connectionState === 'closed' ? '○ 已断开' : '◌ 连接中…' }}</p>
      </aside>
    </section>
    <section v-else class="card"><p>房间不存在、已过期或仍在加载中。</p></section>
  </main>
</template>
