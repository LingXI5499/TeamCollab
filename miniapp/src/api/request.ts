const BASE_URL = 'http://localhost:8080'

interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  header?: any
}

export function request<T = any>(options: RequestOptions): Promise<T> {
  return new Promise((resolve, reject) => {
    const token = uni.getStorageSync('teamtask_token')
    const header: any = {
      'Content-Type': 'application/json',
      ...options.header
    }
    if (token) {
      header.Authorization = `Bearer ${token}`
    }

    uni.request({
      url: `${BASE_URL}/api${options.url}`,
      method: options.method || 'GET',
      data: options.data,
      header,
      success: (res: any) => {
        const body = res.data
        if (body && typeof body.code === 'number') {
          if (body.code === 0) {
            resolve(body.data as T)
          } else if (body.code === 401) {
            uni.removeStorageSync('teamtask_token')
            uni.removeStorageSync('teamtask_user')
            uni.reLaunch({ url: '/pages/login/index' })
            reject(new Error(body.message || '登录已过期'))
          } else {
            uni.showToast({ title: body.message || '请求失败', icon: 'none' })
            reject(new Error(body.message || '请求失败'))
          }
        } else {
          resolve(body as T)
        }
      },
      fail: (err) => {
        uni.showToast({ title: '网络连接失败', icon: 'none' })
        reject(err)
      }
    })
  })
}

export function uploadFile(options: {
  url: string
  filePath: string
  name?: string
  formData?: any
}): Promise<any> {
  return new Promise((resolve, reject) => {
    const token = uni.getStorageSync('teamtask_token')
    const header: any = {}
    if (token) {
      header.Authorization = `Bearer ${token}`
    }

    uni.uploadFile({
      url: `${BASE_URL}/api${options.url}`,
      filePath: options.filePath,
      name: options.name || 'file',
      formData: options.formData || {},
      header,
      success: (res) => {
        try {
          const body = JSON.parse(res.data)
          if (body.code === 0) {
            resolve(body.data)
          } else {
            uni.showToast({ title: body.message || '上传失败', icon: 'none' })
            reject(new Error(body.message))
          }
        } catch (e) {
          reject(e)
        }
      },
      fail: (err) => {
        uni.showToast({ title: '上传失败', icon: 'none' })
        reject(err)
      }
    })
  })
}

export function downloadFile(fileId: number, fileName: string): Promise<string> {
  return new Promise((resolve, reject) => {
    const token = uni.getStorageSync('teamtask_token')
    const header: any = {}
    if (token) {
      header.Authorization = `Bearer ${token}`
    }

    uni.downloadFile({
      url: `${BASE_URL}/api/files/${fileId}/download`,
      header,
      success: (res) => {
        if (res.statusCode === 200) {
          resolve(res.tempFilePath)
        } else {
          reject(new Error('下载失败'))
        }
      },
      fail: (err) => {
        uni.showToast({ title: '下载失败', icon: 'none' })
        reject(err)
      }
    })
  })
}

export function connectWebSocket(onMessage: (data: any) => void) {
  const token = uni.getStorageSync('teamtask_token')
  if (!token) return null

  const url = `ws://localhost:8080/ws/chat?token=${token}`
  const socket = uni.connectSocket({ url })

  socket.onOpen(() => {
    console.log('WebSocket connected')
  })

  socket.onMessage((event) => {
    try {
      const payload = JSON.parse(event.data as string)
      onMessage(payload)
    } catch (e) {
      console.error('WebSocket message parse error', e)
    }
  })

  socket.onError((err) => {
    console.error('WebSocket error', err)
  })

  return socket
}
