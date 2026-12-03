// 全局字典：与后端 Enums 保持一致，前端统一取值与展示文案。

export const RESOURCE_TYPES = [
  { value: 'TEACHING', label: '教学资源' },
  { value: 'COMPETITION', label: '竞赛资料' }
]

export const CATEGORIES = [
  { value: 'COURSEWARE', label: '课件' },
  { value: 'LAB_GUIDE', label: '实验指导' },
  { value: 'CODE_SAMPLE', label: '代码示例' },
  { value: 'TRAINING_DOC', label: '实训文档' },
  { value: 'EXAM_PAPER', label: '试卷/真题' },
  { value: 'NOTICE', label: '竞赛通知' },
  { value: 'PAST_PAPER', label: '历年真题' },
  { value: 'PREP_HANDOUT', label: '备赛讲义' },
  { value: 'AWARD_CASE', label: '获奖案例' }
]

export const ROLES = [
  { value: 'ADMIN', label: '管理员', tag: 'danger' },
  { value: 'TEACHER', label: '教师', tag: 'warning' },
  { value: 'STUDENT', label: '学生', tag: 'info' }
]

export const AUDIT_STATUS = [
  { value: 'PENDING', label: '待审核', tag: 'warning' },
  { value: 'APPROVED', label: '已通过', tag: 'success' },
  { value: 'REJECTED', label: '已驳回', tag: 'danger' }
]

export const SHELF_STATUS = [
  { value: 'ON', label: '已上架', tag: 'success' },
  { value: 'OFF', label: '已下架', tag: 'info' }
]

export const SOURCE_LABELS = {
  cf: '协同过滤',
  'cf-cache': '推荐缓存',
  'cold-start-hot': '新用户热门',
  'fallback-error': '推荐服务异常，已降级热门',
  'fallback-empty': '无推荐结果，已降级热门'
}

export const SOURCE_TAGS = {
  cf: 'success',
  'cf-cache': 'primary',
  'cold-start-hot': 'info',
  'fallback-error': 'warning',
  'fallback-empty': 'warning'
}

export const BEHAVIOR_TYPES = [
  { value: 'VIEW', label: '浏览' },
  { value: 'DOWNLOAD', label: '下载' },
  { value: 'FAVORITE', label: '收藏' }
]

export const LINK_STATUS = [
  { value: 'PENDING', label: '待审核', tag: 'warning' },
  { value: 'APPROVED', label: '已通过', tag: 'success' },
  { value: 'REJECTED', label: '已驳回', tag: 'danger' }
]

export const USER_STATUS = [
  { value: 'ACTIVE', label: '正常', tag: 'success' },
  { value: 'DISABLED', label: '已停用', tag: 'info' }
]

export const OFFERING_STATUS = [
  { value: 'OPEN', label: '开课中', tag: 'success' },
  { value: 'CLOSED', label: '已结课', tag: 'info' }
]

export const COMPETITION_LEVELS = ['国家级', '省级', '校级', '行业级']

/** 通用：在字典里找 value 对应项 */
export function findDict(list, value) {
  return list.find((item) => item.value === value) || null
}

/** 通用：取字典文案，找不到返回 fallback */
export function labelOf(list, value, fallback = '—') {
  const hit = findDict(list, value)
  return hit ? hit.label : (value || fallback)
}

/** 通用：取字典 tag 类型，找不到返回 info */
export function tagOf(list, value) {
  const hit = findDict(list, value)
  return hit && hit.tag ? hit.tag : 'info'
}

export const resourceTypeLabel = (value) => labelOf(RESOURCE_TYPES, value)
export const resourceTypeTag = (value) => (value === 'COMPETITION' ? 'warning' : 'primary')
export const categoryLabel = (value) => labelOf(CATEGORIES, value)
export const roleLabel = (value) => labelOf(ROLES, value)
export const roleTag = (value) => tagOf(ROLES, value)
export const auditStatusLabel = (value) => labelOf(AUDIT_STATUS, value)
export const auditStatusTag = (value) => tagOf(AUDIT_STATUS, value)
export const shelfStatusLabel = (value) => labelOf(SHELF_STATUS, value)
export const shelfStatusTag = (value) => tagOf(SHELF_STATUS, value)
export const behaviorLabel = (value) => labelOf(BEHAVIOR_TYPES, value)
export const linkStatusLabel = (value) => labelOf(LINK_STATUS, value)
export const linkStatusTag = (value) => tagOf(LINK_STATUS, value)
export const userStatusLabel = (value) => labelOf(USER_STATUS, value)
export const userStatusTag = (value) => tagOf(USER_STATUS, value)
export const offeringStatusLabel = (value) => labelOf(OFFERING_STATUS, value)
export const sourceLabel = (value) => SOURCE_LABELS[value] || value || '热门推荐'
export const sourceTag = (value) => SOURCE_TAGS[value] || 'info'

/** 把 "a,b,c" 形式的标签串拆成数组 */
export function splitTags(tags) {
  if (!tags) return []
  return String(tags)
    .split(/[,，;；、]+/)
    .map((item) => item.trim())
    .filter(Boolean)
}
