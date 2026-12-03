// 通用格式化与浏览器下载工具。

/** 补零：1 → "01" */
const pad2 = (value) => String(value).padStart(2, '0')

/**
 * 宽松解析后端时间字符串：兼容 "2026-12-03 10:00:00" 与 ISO 格式，解析失败返回 null。
 */
function toDate(value) {
  if (!value) return null
  const date = new Date(String(value).replace(' ', 'T'))
  return Number.isNaN(date.getTime()) ? null : date
}

export function formatDate(value) {
  if (!value) return '—'
  const date = toDate(value)
  if (!date) return String(value)
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())} ${pad2(date.getHours())}:${pad2(date.getMinutes())}`
}

export function formatSize(bytes) {
  const size = Number(bytes)
  if (!size || size < 0) return '—'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

export function formatScore(score) {
  const num = Number(score)
  if (Number.isNaN(num)) return '—'
  return `${(num <= 1 ? num * 100 : num).toFixed(0)}%`
}

export function readUser() {
  try {
    return JSON.parse(localStorage.getItem('user') || 'null')
  } catch (e) {
    return null
  }
}

export function saveUser(user) {
  localStorage.setItem('user', JSON.stringify(user))
}

export function hasRole(...roles) {
  const user = readUser()
  return !!user && roles.includes(user.role)
}

/** 带 token 的 blob 下载（下载接口需要 Authorization 头，无法直接 window.open） */
export async function downloadWithToken(url, fallbackName) {
  const token = localStorage.getItem('token')
  const response = await fetch(url, {
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  if (!response.ok) {
    throw new Error(`下载失败（${response.status}）`)
  }
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    const body = await response.json()
    throw new Error(body?.message || '下载失败，请稍后重试')
  }
  const blob = await response.blob()
  const objectUrl = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = objectUrl
  link.download = fallbackName || 'download'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(objectUrl)
}
