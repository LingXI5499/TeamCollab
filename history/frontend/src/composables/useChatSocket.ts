import { onUnmounted, ref } from 'vue'
import { tokenStore } from '@/api/http'

/**
 * 群聊 WebSocket 连接（下行推送）。
 *
 * 为什么封装成 composable 而不是组件内直连：
 *   重连退避、心跳、订阅恢复这三件事每个用到 WS 的页面都要写一遍，
 *   写在组件里必然出现"某页忘了恢复订阅"的 bug。
 *
 * 协议（与后端 ChatWebSocketHandler 对齐）：
 *   上行：{type:'SUBSCRIBE'|'UNSUBSCRIBE', channelId} / {type:'PING'}
 *   下行：CONNECTED / SUBSCRIBED / PONG / ERROR / MESSAGE / RECALL
 *
 * 注意：token 放在 query 里，因为浏览器 WebSocket 不能自定义 Header。
 * 所以 access token 必须是短期的（后端配的 2 小时），不能拿 refresh token 来连。
 */
export interface ChatPushFrame {
  type: string
  channelId?: number | string
  messageId?: number | string
  senderId?: number | string
  msgType?: string
  message?: string
}

export function useChatSocket(onPush: (frame: ChatPushFrame) => void) {
  const connected = ref(false)
  const connecting = ref(false)

  let socket: WebSocket | null = null
  let heartbeatTimer: number | undefined
  let reconnectTimer: number | undefined
  let retry = 0
  let manualClose = false
  // 已订阅的频道：断线重连后要自动补订阅，否则"重连成功但收不到消息"
  const subscribed = new Set<string>()

  function buildUrl(): string {
    const token = tokenStore.getAccess()
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws'
    // 开发期走 vite 代理（同源 /ws），生产期同域反代，所以不拼 host
    return `${scheme}://${location.host}/ws/chat?token=${encodeURIComponent(token)}`
  }

  function connect() {
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
      return
    }
    if (!tokenStore.getAccess()) {
      // 没登录不连，避免制造 401 噪音
      return
    }
    manualClose = false
    connecting.value = true

    try {
      socket = new WebSocket(buildUrl())
    } catch {
      connecting.value = false
      scheduleReconnect()
      return
    }

    socket.onopen = () => {
      connected.value = true
      connecting.value = false
      retry = 0
      // 重连后补订阅
      subscribed.forEach((channelId) => sendFrame({ type: 'SUBSCRIBE', channelId }))
      startHeartbeat()
    }

    socket.onmessage = (event) => {
      try {
        const frame = JSON.parse(event.data) as ChatPushFrame
        onPush(frame)
      } catch {
        // 非 JSON 帧直接忽略：服务端只发 JSON
      }
    }

    socket.onerror = () => {
      // onerror 之后一定会有 onclose，重连逻辑统一放 onclose
      connecting.value = false
    }

    socket.onclose = () => {
      connected.value = false
      connecting.value = false
      stopHeartbeat()
      socket = null
      if (!manualClose) {
        scheduleReconnect()
      }
    }
  }

  // 退避重连：1s、2s、4s…最多 30s，避免服务端刚重启就被大量重连打满
  function scheduleReconnect() {
    if (manualClose || reconnectTimer) return
    const delay = Math.min(30_000, 1000 * 2 ** retry)
    retry += 1
    reconnectTimer = window.setTimeout(() => {
      reconnectTimer = undefined
      connect()
    }, delay)
  }

  // 心跳：25 秒一次（后端空闲超时 5 分钟，留足余量）
  function startHeartbeat() {
    stopHeartbeat()
    heartbeatTimer = window.setInterval(() => sendFrame({ type: 'PING' }), 25_000)
  }

  function stopHeartbeat() {
    if (heartbeatTimer) {
      window.clearInterval(heartbeatTimer)
      heartbeatTimer = undefined
    }
  }

  function sendFrame(frame: Record<string, unknown>) {
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify(frame))
      return true
    }
    return false
  }

  function subscribe(channelId: string) {
    subscribed.add(channelId)
    // 没连上也没关系：onopen 时会统一补订阅
    sendFrame({ type: 'SUBSCRIBE', channelId })
  }

  function unsubscribe(channelId: string) {
    subscribed.delete(channelId)
    sendFrame({ type: 'UNSUBSCRIBE', channelId })
  }

  function disconnect() {
    manualClose = true
    stopHeartbeat()
    if (reconnectTimer) {
      window.clearTimeout(reconnectTimer)
      reconnectTimer = undefined
    }
    socket?.close()
    socket = null
    connected.value = false
  }

  onUnmounted(disconnect)

  return { connected, connecting, connect, subscribe, unsubscribe, disconnect }
}
