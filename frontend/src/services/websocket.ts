export type GameEvent = {
  type: string
  eventId?: string
  sequence?: number
  matchId?: string
  actorId?: number
  first?: { row: number; col: number }
  second?: { row: number; col: number }
  path?: Array<{ row: number; col: number }>
  score?: number
  remaining?: number
  eliminatedPairs?: number
  status?: string
  winnerId?: number | null
  reshuffled?: boolean
  boardVersion?: number
}

/** Thin transport wrapper. Room subscription and event reducers are added with matchmaking. */
export class GameSocket {
  private socket: WebSocket | null = null
  private lastSequence = 0
  private shouldReconnect = true
  private reconnectAttempts = 0
  private reconnectTimer: number | undefined
  private onEvent: ((event: GameEvent) => void) | undefined
  private onState: ((state: 'open' | 'closed') => void) | undefined
  private token = ''

  connect(onEvent: (event: GameEvent) => void, onState?: (state: 'open' | 'closed') => void, token?: string) {
    this.shouldReconnect = true
    this.onEvent = onEvent
    this.onState = onState
    this.token = token ?? ''
    this.open()
  }

  private open() {
    const baseUrl = import.meta.env.VITE_WS_URL ?? `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws`
    const url = this.token ? `${baseUrl}${baseUrl.includes('?') ? '&' : '?'}token=${encodeURIComponent(this.token)}` : baseUrl
    this.socket = new WebSocket(url)
    this.socket.onopen = () => { this.reconnectAttempts = 0; this.onState?.('open') }
    this.socket.onclose = () => {
      this.onState?.('closed')
      if (this.shouldReconnect && this.reconnectAttempts < 5) {
        this.reconnectAttempts += 1
        this.reconnectTimer = window.setTimeout(() => this.open(), 1000 * this.reconnectAttempts)
      }
    }
    this.socket.onmessage = (message) => {
      if (message.data === 'PONG') return
      const event = JSON.parse(message.data) as GameEvent
      if (event.sequence && event.sequence <= this.lastSequence) return
      if (event.sequence) this.lastSequence = event.sequence
      this.onEvent?.(event)
    }
  }

  ping() {
    this.socket?.send('PING')
  }

  close() {
    this.shouldReconnect = false
    if (this.reconnectTimer) window.clearTimeout(this.reconnectTimer)
    this.socket?.close()
    this.socket = null
    this.lastSequence = 0
  }
}
