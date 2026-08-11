const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? ''

export interface UserView {
  id: number
  email: string
  displayName: string
  rating: number
}

export interface LoginResponse {
  token: string
  user: UserView
}

export interface RoomState {
  roomId: string
  matchId: string
  status: string
  playerA: UserView
  playerB: UserView
  createdAt: string
}

export interface Position { row: number; col: number }

export interface GameSnapshot {
  matchId: string
  roomId: string
  boardSize: number
  board: string[]
  score: number
  opponentScore: number
  remaining: number
  opponentRemaining: number
  totalPairs: number
  eliminatedPairs: number
  opponentEliminatedPairs: number
  boardVersion: number
  sequence: number
  status: 'PLAYING' | 'FINISHED'
  winnerId: number | null
}

export interface LeaderboardEntry {
  userId: number
  displayName: string
  email: string
  rating: number
}

function authHeaders(token?: string): Record<string, string> {
  return token ? { Authorization: `Bearer ${token}` } : {}
}

async function readError(response: Response, fallback: string) {
  try {
    const body = await response.json() as { message?: string; error?: string }
    const message = body.message ?? body.error
    if (!message) return fallback

    const translations: Record<string, string> = {
      'Invalid credentials': '邮箱或密码错误',
      'Not authenticated': '未登录或登录状态已过期',
      'Unauthorized': '未登录或登录状态已过期',
      'Forbidden': '没有权限执行此操作',
      'Room not found': '房间不存在',
      'Current room not found': '当前房间不存在',
      'Game not found': '对局不存在',
      'Game is not running': '对局已结束',
      'Player is not in this game': '当前玩家不在此对局中',
      'Board version is stale': '棋盘已变化，请刷新后重试',
      'Tiles do not match or cannot be connected within two turns': '方块不相同，或无法在两次转弯内连通',
      'Game is busy, please retry': '对局繁忙，请重试',
      'Matchmaking is busy, please retry': '匹配服务繁忙，请重试',
    }
    if (translations[message]) return translations[message]

    // 未知的英文服务端错误不直接展示，避免中文界面再次出现英文。
    return /[A-Za-z]/.test(message) && !/[\u4e00-\u9fff]/.test(message) ? fallback : message
  } catch {
    return fallback
  }
}

export async function login(email: string, password: string): Promise<LoginResponse> {
  const response = await fetch(`${API_BASE_URL}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  })
  if (!response.ok) throw new Error(await readError(response, '邮箱或密码错误'))
  return response.json() as Promise<LoginResponse>
}

export async function healthCheck() {
  const response = await fetch(`${API_BASE_URL}/api/health`)
  return response.json() as Promise<{ status: string; service: string; time: string }>
}

export async function currentUser(token: string): Promise<UserView> {
  const response = await fetch(`${API_BASE_URL}/api/auth/me`, { headers: authHeaders(token) })
  if (!response.ok) throw new Error('登录状态已过期')
  return response.json() as Promise<UserView>
}

export async function logout(token: string) {
  await fetch(`${API_BASE_URL}/api/auth/logout`, { method: 'POST', headers: authHeaders(token) })
}

export async function joinMatch(token: string) {
  const response = await fetch(`${API_BASE_URL}/api/matchmaking/join`, {
    method: 'POST',
    headers: authHeaders(token),
  })
  if (!response.ok) throw new Error(await readError(response, '无法加入匹配队列'))
  return response.json() as Promise<{ status: 'WAITING' | 'MATCHED'; room: RoomState | null }>
}

export async function cancelMatch(token: string) {
  await fetch(`${API_BASE_URL}/api/matchmaking/cancel`, { method: 'POST', headers: authHeaders(token) })
}

export async function currentRoom(token: string) {
  const response = await fetch(`${API_BASE_URL}/api/rooms/current`, { headers: authHeaders(token) })
  if (!response.ok) throw new Error('无法加载当前房间')
  return response.json() as Promise<{ room: RoomState | null }>
}

export async function leaveCurrentRoom(token: string) {
  await fetch(`${API_BASE_URL}/api/rooms/current/leave`, { method: 'POST', headers: authHeaders(token) })
}

export async function gameSnapshot(token: string) {
  const response = await fetch(`${API_BASE_URL}/api/games/current/snapshot`, { headers: authHeaders(token) })
  if (!response.ok) throw new Error('无法加载棋盘')
  return response.json() as Promise<GameSnapshot>
}

export async function recoverGame(token: string) {
  const response = await fetch(`${API_BASE_URL}/api/games/current/recover`, {
    method: 'POST',
    headers: authHeaders(token),
  })
  if (!response.ok) throw new Error(await readError(response, '无法恢复棋盘'))
  return response.json() as Promise<{ reshuffled: boolean; snapshot: GameSnapshot }>
}

export async function eliminate(token: string, matchId: string, boardVersion: number,
                                first: Position, second: Position) {
  const response = await fetch(`${API_BASE_URL}/api/games/${matchId}/eliminate`, {
    method: 'POST',
    headers: { ...authHeaders(token), 'Content-Type': 'application/json' },
    body: JSON.stringify({ requestId: crypto.randomUUID(), boardVersion, first, second }),
  })
  if (!response.ok) {
    if (response.status === 409) throw new Error('棋盘已变化，请刷新后重试')
    if (response.status === 422) throw new Error('这两个方块无法在两次转弯内连通')
    throw new Error(await readError(response, '消除失败'))
  }
  return response.json() as Promise<{ requestId: string; path: Position[]; reshuffled: boolean; snapshot: GameSnapshot }>
}

export async function leaderboard(limit = 10) {
  const response = await fetch(`${API_BASE_URL}/api/leaderboard?limit=${limit}`)
  if (!response.ok) throw new Error('无法加载排行榜')
  return response.json() as Promise<LeaderboardEntry[]>
}
