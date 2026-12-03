import axios from 'axios'

const http = axios.create({ baseURL: '/api', timeout: 20000 })

/** 清理本地登录态并回到登录页（仅在非登录页时跳转，避免重复刷新） */
function clearSession() {
  localStorage.removeItem('token')
  localStorage.removeItem('user')
  if (location.pathname !== '/login') {
    location.href = '/login'
  }
}

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    // 文件流等非 ApiResult 响应直接返回原始数据
    if (!body || typeof body !== 'object' || !('code' in body)) {
      return body
    }
    if (body.code !== 0) {
      const error = new Error(body.message || '请求失败')
      error.code = body.code
      return Promise.reject(error)
    }
    return body.data
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      clearSession()
    }
    const message =
      error.response?.data?.message ||
      (status === 403 ? '没有权限执行该操作' : '') ||
      error.message ||
      '网络异常，请稍后重试'
    const wrapped = new Error(message)
    wrapped.status = status
    wrapped.code = error.response?.data?.code
    return Promise.reject(wrapped)
  }
)

export default http
