<template>
  <div class="page">
    <el-card>
      <div class="profile">
        <div class="profile-main">
          <el-avatar :size="56" class="avatar">{{ (user.realName || user.username || '?').slice(0, 1) }}</el-avatar>
          <div>
            <div class="profile-name">
              {{ user.realName || user.username }}
              <el-tag size="small" :type="roleTag(user.role)" effect="light">{{ roleLabel(user.role) }}</el-tag>
            </div>
            <div class="muted">账号：{{ user.username }}　注册时间：{{ formatDate(user.createdAt) }}</div>
          </div>
        </div>
        <div class="stat-grid profile-stats">
          <div class="stat-item">
            <div class="stat-value">{{ summary.favoriteCount || 0 }}</div>
            <div class="stat-label">资源收藏</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ summary.linkFavoriteCount || 0 }}</div>
            <div class="stat-label">链接收藏</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ summary.uploadCount || 0 }}</div>
            <div class="stat-label">上传资源</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ summary.behaviorCount || 0 }}</div>
            <div class="stat-label">行为记录</div>
          </div>
        </div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card>
          <template #header>修改资料</template>
          <el-form label-width="80px" @submit.prevent="saveProfile">
            <el-form-item label="姓名">
              <el-input v-model="profileForm.realName" placeholder="请输入真实姓名" maxlength="64" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存资料</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>修改密码</template>
          <el-form label-width="90px" @submit.prevent="changePassword">
            <el-form-item label="原密码">
              <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
            </el-form-item>
            <el-form-item label="新密码">
              <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="6-64 位" />
            </el-form-item>
            <el-form-item label="确认新密码">
              <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="passwordSaving" @click="changePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>

    <el-card>
      <el-tabs v-model="activeTab" @tab-change="onTabChange">
        <el-tab-pane label="我的资源收藏" name="resources">
          <el-table v-loading="loading.resources" :data="favoriteResources" stripe border>
            <el-table-column label="资源标题" min-width="240">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.resource.id)">{{ row.resource.title }}</el-link>
                <div class="muted">{{ categoryLabel(row.resource.category) }} · {{ resourceTypeLabel(row.resource.type) }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="resource.version" label="版本" width="90">
              <template #default="{ row }">{{ row.resource.version || '—' }}</template>
            </el-table-column>
            <el-table-column label="标签" min-width="140">
              <template #default="{ row }">{{ row.resource.tags || '—' }}</template>
            </el-table-column>
            <el-table-column label="收藏时间" width="150">
              <template #default="{ row }">{{ formatDate(row.favoritedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="goDetail(row.resource.id)">查看</el-button>
                <el-button link type="danger" @click="unfavoriteResource(row)">取消收藏</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading.resources && !favoriteResources.length" description="还没有收藏任何资源" :image-size="60" />
        </el-tab-pane>

        <el-tab-pane label="我的链接收藏" name="links">
          <el-table v-loading="loading.links" :data="favoriteLinks" stripe border>
            <el-table-column label="链接标题" min-width="240">
              <template #default="{ row }">
                <el-link type="primary" :href="row.link.url" target="_blank" rel="noopener" underline="never">
                  {{ row.link.title }}
                </el-link>
                <div class="muted url-text">{{ row.link.url }}</div>
              </template>
            </el-table-column>
            <el-table-column label="标签" min-width="140">
              <template #default="{ row }">{{ row.link.tags || '—' }}</template>
            </el-table-column>
            <el-table-column label="收藏时间" width="150">
              <template #default="{ row }">{{ formatDate(row.favoritedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openLink(row.link)">访问</el-button>
                <el-button link type="danger" @click="unfavoriteLink(row)">取消收藏</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading.links && !favoriteLinks.length" description="还没有收藏任何链接" :image-size="60" />
        </el-tab-pane>

        <el-tab-pane label="我上传的资源" name="uploads">
          <el-table v-loading="loading.uploads" :data="uploads" stripe border>
            <el-table-column label="资源标题" min-width="240">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
                <div class="muted">{{ categoryLabel(row.category) }} · {{ resourceTypeLabel(row.type) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="审核状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="auditStatusTag(row.auditStatus)" effect="plain">
                  {{ auditStatusLabel(row.auditStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="上架状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="shelfStatusTag(row.shelfStatus)" effect="plain">
                  {{ shelfStatusLabel(row.shelfStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审核备注" min-width="160">
              <template #default="{ row }">{{ row.auditRemark || '—' }}</template>
            </el-table-column>
            <el-table-column label="热度" width="150">
              <template #default="{ row }">
                <span class="muted">浏览 {{ row.viewCount || 0 }} · 下载 {{ row.downloadCount || 0 }}</span>
              </template>
            </el-table-column>
            <el-table-column label="上传时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading.uploads && !uploads.length" description="还没有上传过资源" :image-size="60" />
        </el-tab-pane>

        <el-tab-pane label="浏览历史" name="history">
          <el-table v-loading="loading.history" :data="history" stripe border>
            <el-table-column label="行为" width="90">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="behaviorTypeTag(row.behaviorType)">
                  {{ behaviorLabel(row.behaviorType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="资源" min-width="260">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.resource.id)">{{ row.resource.title }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="类别" width="120">
              <template #default="{ row }">{{ categoryLabel(row.resource.category) }}</template>
            </el-table-column>
            <el-table-column label="时间" width="160">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!loading.history && !history.length" description="暂无浏览记录" :image-size="60" />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import {
  auditStatusLabel,
  auditStatusTag,
  behaviorLabel,
  categoryLabel,
  resourceTypeLabel,
  roleLabel,
  roleTag,
  shelfStatusLabel,
  shelfStatusTag
} from '../utils/dict'
import { formatDate, readUser, saveUser } from '../utils/format'

const route = useRoute()
const router = useRouter()

const user = reactive(readUser() || {})
const summary = ref({})
const activeTab = ref(route.query.tab === 'uploads' ? 'uploads' : 'resources')

const favoriteResources = ref([])
const favoriteLinks = ref([])
const uploads = ref([])
const history = ref([])
const loading = reactive({ resources: false, links: false, uploads: false, history: false })

const profileForm = reactive({ realName: user.realName || '' })
const profileSaving = ref(false)
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const passwordSaving = ref(false)

function behaviorTypeTag(type) {
  return { VIEW: 'info', DOWNLOAD: 'primary', FAVORITE: 'warning' }[type] || 'info'
}

async function loadSummary() {
  try {
    const data = await http.get('/me')
    summary.value = data || {}
    if (data && data.user) {
      Object.assign(user, data.user)
      profileForm.realName = data.user.realName || ''
      saveUser({ ...(readUser() || {}), ...data.user })
    }
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadTab(tab) {
  if (tab === 'resources') {
    loading.resources = true
    try {
      favoriteResources.value = (await http.get('/me/favorites/resources')) || []
    } catch (e) {
      favoriteResources.value = []
      ElMessage.error(e.message)
    } finally {
      loading.resources = false
    }
    return
  }
  if (tab === 'links') {
    loading.links = true
    try {
      favoriteLinks.value = (await http.get('/me/favorites/links')) || []
    } catch (e) {
      favoriteLinks.value = []
      ElMessage.error(e.message)
    } finally {
      loading.links = false
    }
    return
  }
  if (tab === 'uploads') {
    loading.uploads = true
    try {
      uploads.value = (await http.get('/me/uploads')) || []
    } catch (e) {
      uploads.value = []
      ElMessage.error(e.message)
    } finally {
      loading.uploads = false
    }
    return
  }
  if (tab === 'history') {
    loading.history = true
    try {
      history.value = (await http.get('/me/history', { params: { limit: 30 } })) || []
    } catch (e) {
      history.value = []
      ElMessage.error(e.message)
    } finally {
      loading.history = false
    }
  }
}

function onTabChange(tab) {
  loadTab(tab)
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

function openLink(link) {
  window.open(link.url, '_blank', 'noopener')
}

async function unfavoriteResource(row) {
  try {
    await http.post(`/resources/${row.resource.id}/favorite`)
    ElMessage.success('已取消收藏')
    loadTab('resources')
    loadSummary()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function unfavoriteLink(row) {
  try {
    await http.post(`/links/${row.link.id}/favorite`)
    ElMessage.success('已取消收藏')
    loadTab('links')
    loadSummary()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function saveProfile() {
  if (!profileForm.realName.trim()) {
    ElMessage.warning('姓名不能为空')
    return
  }
  profileSaving.value = true
  try {
    await http.put('/me', { realName: profileForm.realName.trim() })
    user.realName = profileForm.realName.trim()
    const stored = readUser() || {}
    saveUser({ ...stored, realName: user.realName })
    ElMessage.success('资料已更新')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    profileSaving.value = false
  }
}

async function changePassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword) {
    ElMessage.warning('请填写原密码与新密码')
    return
  }
  if (passwordForm.newPassword.length < 6) {
    ElMessage.warning('新密码长度需为 6-64 位')
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  passwordSaving.value = true
  try {
    await http.put('/me/password', {
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功')
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    passwordSaving.value = false
  }
}

onMounted(() => {
  loadSummary()
  loadTab(activeTab.value)
})

watch(
  () => route.query.tab,
  (tab) => {
    const next = ['resources', 'links', 'uploads', 'history'].includes(tab) ? tab : 'resources'
    if (next !== activeTab.value) {
      activeTab.value = next
      loadTab(next)
    }
  }
)
</script>

<style scoped>
.profile {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.profile-main {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar {
  background: #409eff;
  font-size: 20px;
}

.profile-name {
  font-size: 17px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.profile-stats {
  grid-template-columns: repeat(4, minmax(100px, 1fr));
}

.profile-stats .stat-item {
  background: #f7f9fc;
  text-align: center;
}

.url-text {
  margin-top: 2px;
  word-break: break-all;
}
</style>
