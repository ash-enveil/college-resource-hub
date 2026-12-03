<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>章节资源地图</span>
            <span class="muted" style="margin-left: 8px">以章节为骨架查看资源覆盖情况，快速发现缺口</span>
          </div>
          <div class="toolbar">
            <el-select
              v-model="courseId"
              filterable
              placeholder="请选择课程"
              style="width: 260px"
              @change="loadMap"
            >
              <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
            <el-button :disabled="!courseId" :loading="loading" @click="loadMap">刷新</el-button>
          </div>
        </div>
      </template>

      <div class="stat-grid">
        <div class="stat-item">
          <div class="stat-value">{{ data?.chapterCount ?? 0 }}</div>
          <div class="stat-label">章节总数</div>
        </div>
        <div class="stat-item">
          <div class="stat-value ok">{{ data?.coveredChapterCount ?? 0 }}</div>
          <div class="stat-label">已覆盖章节</div>
        </div>
        <div class="stat-item">
          <div class="stat-value">{{ data?.coverageRate ?? 0 }}%</div>
          <div class="stat-label">资源覆盖率</div>
        </div>
        <div class="stat-item">
          <div class="stat-value warn">{{ data?.uncoveredChapterCount ?? 0 }}</div>
          <div class="stat-label">缺口章节</div>
        </div>
        <div class="stat-item">
          <div class="stat-value">{{ data?.resourcesWithoutChapter ?? 0 }}</div>
          <div class="stat-label">未归章节资源</div>
        </div>
      </div>

      <div class="coverage-bar">
        <span class="muted">覆盖率</span>
        <el-progress
          :percentage="Number(data?.coverageRate ?? 0)"
          :stroke-width="12"
          :color="progressColor"
          style="flex: 1"
        />
      </div>
    </el-card>

    <el-alert
      v-if="isAdmin && (data?.resourcesWithoutChapter ?? 0) > 0"
      type="warning"
      show-icon
      :closable="false"
      :title="`有 ${data.resourcesWithoutChapter} 个已上架资源未归入任何章节，建议在资源审核或课程目录中补齐章节归属`"
    />

    <el-card v-if="courseId">
      <template #header>
        <div class="card-head">
          <span>章节列表</span>
          <span class="muted">{{ data?.course?.name || '' }}</span>
        </div>
      </template>

      <el-empty
        v-if="!loading && !nodes.length"
        description="该课程还没有章节，请先在课程目录中维护章节"
        :image-size="70"
      />
      <div v-else class="node-list">
        <div v-for="node in nodes" :key="node.chapterId" class="node" :class="node.covered ? 'node-covered' : 'node-gap'">
          <div class="node-head" @click="toggle(node.chapterId)">
            <div class="node-title-wrap">
              <span class="node-index">{{ node.sortNo ?? '—' }}</span>
              <div>
                <div class="node-title">{{ node.title }}</div>
                <div class="muted node-desc">{{ node.description || '暂无章节说明' }}</div>
              </div>
            </div>
            <div class="node-right">
              <el-tag v-if="node.covered" type="success" effect="light">
                已覆盖 · {{ node.resourceCount }} 个资源
              </el-tag>
              <el-tag v-else type="warning" effect="light">缺口 · 暂无资源</el-tag>
              <el-button
                v-if="!node.covered && isTeacherOrAdmin"
                type="primary"
                size="small"
                plain
                @click.stop="goUpload(node)"
              >
                去上传
              </el-button>
              <span class="node-toggle muted">{{ expanded.has(node.chapterId) ? '收起' : '展开' }}</span>
            </div>
          </div>

          <div v-show="expanded.has(node.chapterId)" class="node-body">
            <el-empty v-if="!node.resources?.length" description="该章节还没有资源" :image-size="50" />
            <el-table v-else :data="node.resources" size="small" border>
              <el-table-column label="资源标题" min-width="240">
                <template #default="{ row }">
                  <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
                </template>
              </el-table-column>
              <el-table-column label="类别" width="120">
                <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
              </el-table-column>
              <el-table-column label="版本" width="100">
                <template #default="{ row }">{{ row.version || '—' }}</template>
              </el-table-column>
              <el-table-column label="标签" min-width="180">
                <template #default="{ row }">{{ row.tags || '—' }}</template>
              </el-table-column>
              <el-table-column label="上传时间" width="150">
                <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
              </el-table-column>
            </el-table>
          </div>
        </div>
      </div>
    </el-card>

    <el-empty v-else description="请选择课程查看章节资源地图" :image-size="80" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { categoryLabel } from '../utils/dict'
import { formatDate, hasRole } from '../utils/format'

const route = useRoute()
const router = useRouter()

const courses = ref([])
const courseId = ref(null)
const data = ref(null)
const loading = ref(false)
const expanded = ref(new Set())

const isAdmin = computed(() => hasRole('ADMIN'))
const isTeacherOrAdmin = computed(() => hasRole('TEACHER', 'ADMIN'))
const nodes = computed(() => data.value?.nodes || [])
const progressColor = computed(() => {
  const rate = Number(data.value?.coverageRate ?? 0)
  if (rate >= 80) return '#67c23a'
  if (rate >= 50) return '#e6a23c'
  return '#f56c6c'
})

async function loadCourses() {
  try {
    courses.value = (await http.get('/catalog/courses')) || []
  } catch (e) {
    courses.value = []
    ElMessage.error(e.message)
  }
  const queryId = route.query.courseId ? Number(route.query.courseId) : null
  if (queryId && courses.value.some((item) => item.id === queryId)) {
    courseId.value = queryId
  } else if (courses.value.length) {
    courseId.value = courses.value[0].id
  }
  if (courseId.value) loadMap()
}

async function loadMap() {
  if (!courseId.value) return
  loading.value = true
  try {
    data.value = await http.get(`/catalog/courses/${courseId.value}/map`)
    expanded.value = new Set()
  } catch (e) {
    data.value = null
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function toggle(chapterId) {
  const next = new Set(expanded.value)
  if (next.has(chapterId)) {
    next.delete(chapterId)
  } else {
    next.add(chapterId)
  }
  expanded.value = next
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

function goUpload(node) {
  router.push({
    path: '/upload',
    query: { courseId: courseId.value, chapterId: node.chapterId }
  })
}

onMounted(loadCourses)
</script>

<style scoped>
.ok {
  color: #67c23a;
}

.warn {
  color: #e6a23c;
}

.coverage-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
}

.coverage-bar .muted {
  width: 48px;
}

.node-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.node {
  border: 1px solid #ebeef5;
  border-left-width: 4px;
  border-radius: 8px;
  overflow: hidden;
}

.node-covered {
  border-left-color: #67c23a;
}

.node-gap {
  border-left-color: #e6a23c;
}

.node-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  cursor: pointer;
  background: #fff;
}

.node-head:hover {
  background: #fafcff;
}

.node-title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.node-index {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #f0f2f5;
  color: #606266;
  font-size: 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.node-title {
  font-size: 14px;
  font-weight: 600;
}

.node-desc {
  margin-top: 2px;
}

.node-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

.node-toggle {
  user-select: none;
}

.node-body {
  border-top: 1px solid #ebeef5;
  padding: 12px 16px;
  background: #fafafa;
}
</style>
