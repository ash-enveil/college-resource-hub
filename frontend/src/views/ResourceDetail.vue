<template>
  <div class="page" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-head">
          <div class="title-wrap">
            <el-button link type="primary" @click="back">← 返回列表</el-button>
            <span class="detail-title">{{ resource.title || '资源详情' }}</span>
          </div>
          <div class="actions">
            <el-button :type="favorite ? 'warning' : 'default'" :loading="favLoading" @click="toggleFavorite">
              {{ favorite ? '已收藏' : '收藏' }}
            </el-button>
            <el-button type="primary" :disabled="!resource.filePath" @click="download">下载文件</el-button>
            <el-button v-if="resource.externalUrl" @click="openExternal">外部链接</el-button>
          </div>
        </div>
      </template>

      <el-empty v-if="!loading && !resource.id" description="资源不存在或未上架" />

      <template v-else>
        <div class="tag-list gap-bottom">
          <el-tag :type="resourceTypeTag(resource.type)" effect="light">{{ resourceTypeLabel(resource.type) }}</el-tag>
          <el-tag type="success" effect="plain">{{ categoryLabel(resource.category) }}</el-tag>
          <el-tag v-if="resource.version" type="info" effect="plain">版本 {{ resource.version }}</el-tag>
          <el-tag :type="auditStatusTag(resource.auditStatus)" effect="plain">{{ auditStatusLabel(resource.auditStatus) }}</el-tag>
          <el-tag :type="shelfStatusTag(resource.shelfStatus)" effect="plain">{{ shelfStatusLabel(resource.shelfStatus) }}</el-tag>
          <el-tag v-for="tag in splitTags(resource.tags)" :key="tag" type="info" effect="plain">{{ tag }}</el-tag>
        </div>

        <el-descriptions :column="3" border class="gap-bottom">
          <el-descriptions-item label="资源类型">{{ resourceTypeLabel(resource.type) }}</el-descriptions-item>
          <el-descriptions-item label="资源类别">{{ categoryLabel(resource.category) }}</el-descriptions-item>
          <el-descriptions-item label="版本">{{ resource.version || '—' }}</el-descriptions-item>
          <el-descriptions-item label="所属课程">{{ courseName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="所属章节">{{ chapterTitle || '—' }}</el-descriptions-item>
          <el-descriptions-item label="所属竞赛">{{ competitionName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="文件名">{{ resource.fileName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="文件大小">{{ formatSize(resource.fileSize) }}</el-descriptions-item>
          <el-descriptions-item label="上传者">
            {{ uploaderName || (resource.uploaderId ? `用户 #${resource.uploaderId}` : '—') }}
          </el-descriptions-item>
          <el-descriptions-item label="浏览">{{ resource.viewCount || 0 }}</el-descriptions-item>
          <el-descriptions-item label="下载">{{ resource.downloadCount || 0 }}</el-descriptions-item>
          <el-descriptions-item label="收藏">{{ resource.favoriteCount || 0 }}</el-descriptions-item>
          <el-descriptions-item label="上传时间">{{ formatDate(resource.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ formatDate(resource.updatedAt) }}</el-descriptions-item>
          <el-descriptions-item label="审核备注">{{ resource.auditRemark || '—' }}</el-descriptions-item>
        </el-descriptions>

        <div class="block">
          <div class="block-title">资源说明</div>
          <p class="description">{{ resource.description || '暂无说明' }}</p>
        </div>

        <div v-if="resource.externalUrl" class="block">
          <div class="block-title">外部链接</div>
          <el-link type="primary" :href="resource.externalUrl" target="_blank" rel="noopener">
            {{ resource.externalUrl }}
          </el-link>
        </div>
      </template>
    </el-card>

    <el-card v-if="similarVisible">
      <template #header>
        <div class="card-head">
          <span>相似资源提示</span>
          <span class="muted">基于标题与标签的文本相似度，仅供参考</span>
        </div>
      </template>
      <el-empty v-if="!similarHits.length" description="未发现相似资源" :image-size="60" />
      <el-table v-else :data="similarHits" size="small">
        <el-table-column label="资源" min-width="240">
          <template #default="{ row }">
            <el-link type="primary" underline="never" @click="goDetail(row.resourceId)">{{ row.title }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="相似度" width="110">
          <template #default="{ row }">{{ formatScore(row.score) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="判断依据" min-width="220" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import {
  auditStatusLabel,
  auditStatusTag,
  categoryLabel,
  resourceTypeLabel,
  resourceTypeTag,
  shelfStatusLabel,
  shelfStatusTag,
  splitTags
} from '../utils/dict'
import { downloadWithToken, formatDate, formatScore, formatSize, readUser } from '../utils/format'

const route = useRoute()
const router = useRouter()

const resource = ref({})
const favorite = ref(false)
const loading = ref(false)
const favLoading = ref(false)

const courses = ref([])
const competitions = ref([])
const chapters = ref([])
const uploaderName = ref('')

const similarHits = ref([])
const similarVisible = ref(false)

const courseName = computed(() => {
  const hit = courses.value.find((item) => item.id === resource.value.courseId)
  return hit ? hit.name : ''
})

const competitionName = computed(() => {
  const hit = competitions.value.find((item) => item.id === resource.value.competitionCategoryId)
  return hit ? hit.name : ''
})

const chapterTitle = computed(() => {
  const hit = chapters.value.find((item) => item.id === resource.value.chapterId)
  return hit ? hit.title : ''
})

async function load() {
  loading.value = true
  try {
    const data = await http.get(`/resources/${route.params.id}`)
    resource.value = data.resource || {}
    favorite.value = !!data.favorite
    if (resource.value.auditStatus === 'APPROVED' && resource.value.shelfStatus === 'ON') {
      http.post(`/resources/${resource.value.id}/view`).catch(() => {})
    }
  } catch (e) {
    resource.value = {}
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function toggleFavorite() {
  favLoading.value = true
  try {
    const data = await http.post(`/resources/${route.params.id}/favorite`)
    favorite.value = !!data.favorite
    resource.value.favoriteCount = Math.max(0, (resource.value.favoriteCount || 0) + (data.favorite ? 1 : -1))
    ElMessage.success(data.favorite ? '已收藏' : '已取消收藏')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    favLoading.value = false
  }
}

async function download() {
  try {
    await downloadWithToken(`/api/resources/${route.params.id}/download`, resource.value.fileName || resource.value.title)
    resource.value.downloadCount = (resource.value.downloadCount || 0) + 1
    ElMessage.success('下载已开始')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function openExternal() {
  window.open(resource.value.externalUrl, '_blank', 'noopener')
}

async function loadSimilarHint() {
  const user = readUser()
  if (!user || !['TEACHER', 'ADMIN'].includes(user.role)) {
    similarVisible.value = false
    return
  }
  if (!resource.value.title) return
  try {
    const hits = await http.get('/resources/similar-hint', {
      params: {
        title: resource.value.title,
        tags: resource.value.tags,
        type: resource.value.type,
        excludeId: resource.value.id,
        limit: 5
      }
    })
    similarHits.value = hits || []
    similarVisible.value = true
  } catch (e) {
    // 学生或后端未开放该接口时静默隐藏提示
    similarVisible.value = false
  }
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

function back() {
  if (window.history.length > 1) {
    router.back()
  } else {
    router.push('/resources')
  }
}

onMounted(async () => {
  await load()
  http.get('/catalog/courses').then((data) => { courses.value = data || [] }).catch(() => {})
  http.get('/catalog/competitions').then((data) => { competitions.value = data || [] }).catch(() => {})
  if (resource.value.courseId) {
    http.get(`/catalog/courses/${resource.value.courseId}/chapters`)
      .then((data) => { chapters.value = data || [] })
      .catch(() => {})
  }
  if (resource.value.uploaderId) {
    const user = readUser()
    if (user && user.id === resource.value.uploaderId) {
      uploaderName.value = user.realName || user.username
    }
  }
  loadSimilarHint()
})
</script>

<style scoped>
.title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.detail-title {
  font-size: 17px;
  font-weight: 600;
}

.actions {
  display: flex;
  gap: 8px;
}

.block {
  margin-top: 16px;
}

.block-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 6px;
}

.description {
  margin: 0;
  line-height: 1.8;
  color: #606266;
  white-space: pre-wrap;
}
</style>
