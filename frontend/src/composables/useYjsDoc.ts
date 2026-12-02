import * as Y from 'yjs'
import { onUnmounted, ref, shallowRef } from 'vue'
import { tokenStore } from '@/api/http'

/**
 * 文档协同（Yjs）连接。
 *
 * 分工：
 *   服务端 = 纯中继，把一端的 Yjs update 转给同文档的其他人（后端 DocCollabWebSocketHandler）
 *   客户端 = 真正的 CRDT 端，收到 update 后 Y.applyUpdate 自行合并
 *
 * 为什么 open() 要换一个全新的 Y.Doc：
 *   一个 Y.Doc 对应一篇文档。切文档时若复用同一个 Doc，上一批的 fragment 会串到新文档里。
 *   这里由调用方传入 seed 回调，在连接前把 REST 内容灌进去（用 prosemirrorJSONToYDoc）。
 *
 * 不做 sync step1/step2 的代价：晚加入的人拿到的是已落库内容，可能落后几秒；
 * 要做到"加入即最新"需要 y-websocket 协议或服务端跑 Yjs。
 */
export function useYjsDoc() {
  const ydoc = shallowRef<Y.Doc>(new Y.Doc())
  const connected = ref(false)

  let socket: WebSocket | null = null
  let currentId = ''
  let manualClose = false
  let retry = 0
  let reconnectTimer: number | undefined
  // 应用远端 update 时也会触发 'update' 事件，必须排除，否则无限回环
  let applyingRemote = false

  function buildUrl(): string {
    const token = tokenStore.getAccess()
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws'
    return `${scheme}://${location.host}/ws/docs?docId=${encodeURIComponent(currentId)}&token=${encodeURIComponent(token)}`
  }

  // 本地改动 → 广播
  const onLocalUpdate = (update: Uint8Array, origin: unknown) => {
    if (origin === 'remote' || applyingRemote) return
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(update)
    }
  }

  function connect() {
    if (!currentId || !tokenStore.getAccess()) return
    manualClose = false
    try {
      socket = new WebSocket(buildUrl())
    } catch {
      scheduleReconnect()
      return
    }
    socket.binaryType = 'arraybuffer'

    socket.onopen = () => {
      connected.value = true
      retry = 0
      // 重连后推全量：断线期间的本地编辑要补给别人（CRDT 幂等，重复应用无害）
      if (socket && socket.readyState === WebSocket.OPEN) {
        socket.send(Y.encodeStateAsUpdate(ydoc.value))
      }
    }

    socket.onmessage = (event) => {
      if (!(event.data instanceof ArrayBuffer)) return
      applyingRemote = true
      try {
        Y.applyUpdate(ydoc.value, new Uint8Array(event.data), 'remote')
      } finally {
        applyingRemote = false
      }
    }

    socket.onclose = () => {
      connected.value = false
      socket = null
      if (!manualClose) scheduleReconnect()
    }
  }

  function scheduleReconnect() {
    if (manualClose || reconnectTimer) return
    const delay = Math.min(30_000, 1000 * 2 ** retry)
    retry += 1
    reconnectTimer = window.setTimeout(() => {
      reconnectTimer = undefined
      connect()
    }, delay)
  }

  function closeSocket() {
    manualClose = true
    if (reconnectTimer) {
      window.clearTimeout(reconnectTimer)
      reconnectTimer = undefined
    }
    socket?.close()
    socket = null
    connected.value = false
  }

  // 打开一篇文档：换新的 Y.Doc → 灌初始内容 → 建连接
  function open(docId: string, seed?: (doc: Y.Doc) => void) {
    closeSocket()
    ydoc.value.off('update', onLocalUpdate)
    ydoc.value.destroy()

    const doc = new Y.Doc()
    if (seed) seed(doc)
    ydoc.value = doc
    doc.on('update', onLocalUpdate)
    currentId = docId
    connect()
  }

  onUnmounted(() => {
    closeSocket()
    ydoc.value.off('update', onLocalUpdate)
    ydoc.value.destroy()
  })

  return { ydoc, connected, open, disconnect: closeSocket }
}
