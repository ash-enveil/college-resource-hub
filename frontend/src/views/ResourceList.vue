<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>为你推荐</span>
            <span class="muted" style="margin-left: 8px">基于你的浏览 / 收藏 / 下载行为</span>
          </div>
          <div class="rec-meta">
            <el-tag v-if="recommend.source" size="small" :type="sourceTag(recommend.source)" effect="light">
              {{ sourceLabel(recommend.source) }}
            </el-tag>
            <span v-if="recommend.costMs" class="muted">耗时 {{ recommend.costMs }} ms</span>
            <el-button link type="primary" @click="loadRecommend">换一批</el-button>
          </div>
        </div>
      </template>

      <el-skeleton v-if="recommendLoading" :rows="2" animated />
      <el-empty v-else-if="!recommend.items.length" description="暂无推荐，先浏览几个资源试试" :image-size="70" />
      <div v-else class="rec-grid">
        <div v-for="item in recommend.items" :key="item.id" class="rec-item" @click="goDetail(item.id)">
          <div class="rec-head">
            <span class="rec-title" :title="item.title">{{ item.title }}</span>
            <el-tag v-if="recommend.scores[item.id]" size="small" type="success" effect="plain">
              匹配 {{ formatScore(recommend.scores[item.id]) }}
            </el-tag>
          </div>
          <div class="rec-tags">
            <el-tag size="small" effect="plain">{{ categoryLabel(item.category) }}</el-tag>
            <span class="muted">{{ formatDate(item.createdAt) }}</span>
          </div>
          <div class="rec-foot muted">
            <span>浏览 {{ item.viewCount || 0 }}</span>
            <span>下载 {{ item.downloadCount || 0 }}</span>
            <span>收藏 {{ item.favoriteCount || 0 }}</span>
          </div>
        </div>
      </div>
    </el-card>

    <el-card>
      <template #header>
        <div class="card-head">
          <span>资源检索</span>
          <span class="muted">共 {{ total }} 条结果</span>
        </div>
      </template>

      <el-form class="toolbar gap-bottom" inline @submit.prevent="search">
        <el-form-item label="类型">
          <el-select v-model="query.type" clearable placeholder="全部" style="width: 130px">
            <el-option v-for="item in RESOURCE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="query.category" clearable placeholder="全部" style="width: 140px">
            <el-option v-for="item in CATEGORIES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程">
          <el-select v-model="query.courseId" clearable filterable placeholder="全部" style="width: 180px">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="竞赛">
          <el-select v-model="query.competitionCategoryId" clearable filterable placeholder="全部" style="width: 190px">
            <el-option v-for="c in competitions" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            clearable
            placeholder="标题 / 标签 / 说明"
            style="width: 200px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">检索</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" stripe border>
        <el-table-column label="资源标题" min-width="240">
          <template #default="{ row }">
            <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
            <div class="muted" style="margin-top: 2px">{{ row.description || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="resourceTypeTag(row.type)" effect="plain">{{ resourceTypeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类别" width="110">
          <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
        </el-table-column>
        <el-table-column label="归属" min-width="150">
          <template #default="{ row }">
            <span v-if="row.type === 'TEACHING'">{{ courseName(row.courseId) }}</span>
            <span v-else>{{ competitionName(row.competitionCategoryId) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="version" label="版本" width="90">
          <template #default="{ row }">{{ row.version || '—' }}</template>
        </el-table-column>
        <el-table-column label="标签" min-width="150">
          <template #default="{ row }">
            <div v-if="splitTags(row.tags).length" class="tag-list">
              <el-tag v-for="tag in splitTags(row.tags)" :key="tag" size="small" effect="plain" type="info">{{ tag }}</el-tag>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="热度" width="150">
          <template #default="{ row }">
            <div class="muted">浏览 {{ row.viewCount || 0 }} · 下载 {{ row.downloadCount || 0 }}</div>
            <div class="muted">收藏 {{ row.favoriteCount || 0 }}</div>
          </template>
        </el-table-column>
        <el-table-column label="上传时间" width="150">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goDetail(row.id)">详情</el-button>
            <el-button link type="primary" @click="toggleFavorite(row)">
              {{ favoriteIds.has(row.id) ? '取消收藏' : '收藏' }}
            </el-button>
            <el-button link type="primary" :disabled="!canDownload(row)" @click="download(row)">下载</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        :page-sizes="[10, 12, 20, 50]"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import {
  CATEGORIES,
  RESOURCE_TYPES,
  categoryLabel,
  resourceTypeLabel,
  resourceTypeTag,
  sourceLabel,
  sourceTag,
  splitTags
} from '../utils/dict'
import { downloadWithToken, formatDate, formatScore } from '../utils/format'

const route = useRoute()
const router = useRouter()

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const courses = ref([])
const competitions = ref([])
const favoriteIds = ref(new Set())

const recommendLoading = ref(false)
const recommend = reactive({ items: [], source: '', costMs: 0, scores: {} })

const query = reactive({
  type: route.query.type || '',
  category: route.query.category || '',
  courseId: route.query.courseId ? Number(route.query.courseId) : null,
  competitionCategoryId: route.query.competitionCategoryId ? Number(route.query.competitionCategoryId) : null,
  keyword: route.query.keyword || '',
  page: 1,
  size: 12
})

// 课程/竞赛分类在一次渲染中会被反复查询，预先建 id → name 索引，避免逐格线性查找
const courseNameMap = computed(() => new Map(courses.value.map((item) => [item.id, item.name])))
const competitionNameMap = computed(() => new Map(competitions.value.map((item) => [item.id, item.name])))

function courseName(id) {
  const name = courseNameMap.value.get(id)
  return name === undefined ? '—' : name
}

function competitionName(id) {
  const name = competitionNameMap.value.get(id)
  return name === undefined ? '—' : name
}

function canDownload(row) {
  return !!(row.filePath || row.externalUrl)
}

function loadFavoriteIds() {
  http.get('/me/favorites/resources')
    .then((list) => {
      favoriteIds.value = new Set((list || []).map((item) => item.resource?.id).filter(Boolean))
    })
    .catch(() => {})
}

/** 组装检索条件：空值不下发，避免后端把空串当成筛选值 */
function buildParams() {
  const params = { ...query }
  Object.keys(params).forEach((key) => {
    if (params[key] === '' || params[key] === null || params[key] === undefined) {
      delete params[key]
    }
  })
  return params
}

async function load() {
  loading.value = true
  try {
    const data = await http.get('/resources', { params: buildParams() })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    rows.value = []
    total.value = 0
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadRecommend() {
  recommendLoading.value = true
  try {
    const data = await http.get('/recommend', { params: { topN: 6 } })
    recommend.items = data.items || []
    recommend.source = data.source || ''
    recommend.costMs = data.costMs || 0
    recommend.scores = data.scores || {}
  } catch (e) {
    recommend.items = []
    recommend.source = ''
    recommend.costMs = 0
    recommend.scores = {}
  } finally {
    recommendLoading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

function reset() {
  query.type = ''
  query.category = ''
  query.courseId = null
  query.competitionCategoryId = null
  query.keyword = ''
  query.page = 1
  load()
}

function onPageChange(page) {
  query.page = page
  load()
}

function onSizeChange(size) {
  query.size = size
  query.page = 1
  load()
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

async function toggleFavorite(row) {
  try {
    const data = await http.post(`/resources/${row.id}/favorite`)
    const next = new Set(favoriteIds.value)
    if (data.favorite) {
      next.add(row.id)
      row.favoriteCount = (row.favoriteCount || 0) + 1
    } else {
      next.delete(row.id)
      row.favoriteCount = Math.max(0, (row.favoriteCount || 0) - 1)
    }
    favoriteIds.value = next
    ElMessage.success(data.favorite ? '已收藏' : '已取消收藏')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function download(row) {
  if (row.filePath) {
    try {
      await downloadWithToken(`/api/resources/${row.id}/download`, row.fileName || row.title)
      row.downloadCount = (row.downloadCount || 0) + 1
    } catch (e) {
      ElMessage.error(e.message)
    }
    return
  }
  window.open(row.externalUrl, '_blank', 'noopener')
}

onMounted(async () => {
  await load()
  loadRecommend()
  loadFavoriteIds()
  http.get('/catalog/courses').then((data) => { courses.value = data || [] }).catch(() => {})
  http.get('/catalog/competitions').then((data) => { competitions.value = data || [] }).catch(() => {})
})
</script>

<style scoped>
.rec-meta {
  display: flex;
  align-items: center;
  gap: 12px;
}

.rec-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.rec-item {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px 14px;
  cursor: pointer;
  transition: all 0.15s;
  background: #fff;
}

.rec-item:hover {
  border-color: #409eff;
  box-shadow: 0 2px 12px rgba(64, 158, 255, 0.12);
}

.rec-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.rec-title {
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.rec-tags {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.rec-foot {
  display: flex;
  gap: 12px;
}
</style>
