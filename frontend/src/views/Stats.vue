<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>平台数据概览</span>
            <span class="muted" style="margin-left: 8px">资源、课程、用户与行为统计</span>
          </div>
          <div class="toolbar">
            <el-select v-model="days" style="width: 130px" @change="loadCharts">
              <el-option label="近 7 天" :value="7" />
              <el-option label="近 30 天" :value="30" />
              <el-option label="近 90 天" :value="90" />
            </el-select>
            <el-button @click="loadAll">刷新</el-button>
          </div>
        </div>
      </template>

      <div class="stat-grid">
        <div v-for="card in overviewCards" :key="card.key" class="stat-item">
          <div class="stat-value">{{ overview[card.key] ?? 0 }}</div>
          <div class="stat-label">{{ card.label }}</div>
        </div>
      </div>
    </el-card>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card>
          <template #header>近 {{ days }} 天资源上传趋势</template>
          <div ref="trendRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>近 {{ days }} 天行为趋势（浏览 / 下载 / 收藏）</template>
          <div ref="behaviorRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card>
          <template #header>按课程资源量 Top 10</template>
          <div ref="courseRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>按竞赛资源量 Top 10</template>
          <div ref="competitionRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-head">
              <span>热门资源 Top 10</span>
              <span class="muted">按浏览 + 下载×3 + 收藏×2 排序</span>
            </div>
          </template>
          <el-table :data="topResources" size="small" border>
            <el-table-column label="资源" min-width="200">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="类别" width="100">
              <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
            </el-table-column>
            <el-table-column prop="viewCount" label="浏览" width="80" />
            <el-table-column prop="downloadCount" label="下载" width="80" />
            <el-table-column prop="favoriteCount" label="收藏" width="80" />
            <el-table-column prop="activityScore" label="活跃度" width="90" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <div class="card-head">
              <span>低活跃资源（建议整理）</span>
              <el-button size="small" type="primary" plain :loading="exporting" @click="exportCsv">导出 CSV</el-button>
            </div>
          </template>
          <el-table :data="lowActivity" size="small" border>
            <el-table-column label="资源" min-width="200">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="类别" width="100">
              <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
            </el-table-column>
            <el-table-column prop="viewCount" label="浏览" width="80" />
            <el-table-column prop="downloadCount" label="下载" width="80" />
            <el-table-column prop="activityScore" label="活跃度" width="90" />
            <el-table-column label="创建时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { categoryLabel } from '../utils/dict'
import { downloadWithToken, formatDate } from '../utils/format'

const router = useRouter()

const overview = ref({})
const topResources = ref([])
const lowActivity = ref([])
const days = ref(30)
const exporting = ref(false)

const trendRef = ref(null)
const behaviorRef = ref(null)
const courseRef = ref(null)
const competitionRef = ref(null)

let trendChart = null
let behaviorChart = null
let courseChart = null
let competitionChart = null

const overviewCards = [
  { key: 'resourceTotal', label: '资源总数' },
  { key: 'teachingTotal', label: '教学资源' },
  { key: 'competitionTotal', label: '竞赛资料' },
  { key: 'pendingAudit', label: '待审核' },
  { key: 'approvedTotal', label: '已通过' },
  { key: 'onShelfTotal', label: '已上架' },
  { key: 'courseTotal', label: '课程数' },
  { key: 'competitionCategoryTotal', label: '竞赛分类' },
  { key: 'userTotal', label: '启用用户' },
  { key: 'externalLinkTotal', label: '外链总数' },
  { key: 'linkApproved', label: '外链已通过' },
  { key: 'linkPending', label: '外链待审核' },
  { key: 'viewTotal', label: '总浏览' },
  { key: 'downloadTotal', label: '总下载' },
  { key: 'favoriteTotal', label: '总收藏' }
]

function ensureChart(instance, element) {
  if (!element) return null
  if (!instance) return echarts.init(element)
  return instance
}

function renderTrend(list) {
  trendChart = ensureChart(trendChart, trendRef.value)
  if (!trendChart) return
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 45, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', boundaryGap: false, data: list.map((item) => String(item.date).slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        name: '上传量',
        type: 'line',
        smooth: true,
        showSymbol: false,
        areaStyle: { opacity: 0.15 },
        itemStyle: { color: '#409eff' },
        data: list.map((item) => item.count)
      }
    ]
  }, true)
}

function renderBehavior(list) {
  behaviorChart = ensureChart(behaviorChart, behaviorRef.value)
  if (!behaviorChart) return
  const colors = { VIEW: '#409eff', DOWNLOAD: '#67c23a', FAVORITE: '#e6a23c' }
  const names = { VIEW: '浏览', DOWNLOAD: '下载', FAVORITE: '收藏' }
  behaviorChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { top: 0 },
    grid: { left: 45, right: 20, top: 40, bottom: 30 },
    xAxis: { type: 'category', boundaryGap: false, data: list.map((item) => String(item.date).slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: ['VIEW', 'DOWNLOAD', 'FAVORITE'].map((key) => ({
      name: names[key],
      type: 'line',
      smooth: true,
      showSymbol: false,
      itemStyle: { color: colors[key] },
      data: list.map((item) => item[key] ?? 0)
    }))
  }, true)
}

function renderByCourse(list) {
  courseChart = ensureChart(courseChart, courseRef.value)
  if (!courseChart) return
  courseChart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 100, right: 30, top: 20, bottom: 30 },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: { type: 'category', inverse: true, data: list.map((item) => item.name) },
    series: [
      {
        name: '资源数',
        type: 'bar',
        barMaxWidth: 18,
        itemStyle: { color: '#409eff', borderRadius: [0, 4, 4, 0] },
        data: list.map((item) => item.resourceCount)
      }
    ]
  }, true)
}

function renderByCompetition(list) {
  competitionChart = ensureChart(competitionChart, competitionRef.value)
  if (!competitionChart) return
  competitionChart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 45, right: 20, top: 30, bottom: 70 },
    xAxis: {
      type: 'category',
      data: list.map((item) => item.name),
      axisLabel: { interval: 0, rotate: 20, width: 90, overflow: 'truncate' }
    },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        name: '资源数',
        type: 'bar',
        barMaxWidth: 32,
        itemStyle: { color: '#67c23a', borderRadius: [4, 4, 0, 0] },
        data: list.map((item) => item.resourceCount)
      }
    ]
  }, true)
}

async function loadOverview() {
  try {
    overview.value = (await http.get('/admin/stats/overview')) || {}
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadTables() {
  try {
    const [top, low] = await Promise.all([
      http.get('/admin/stats/top', { params: { limit: 10 } }),
      http.get('/admin/stats/low-activity', { params: { limit: 10 } })
    ])
    topResources.value = top || []
    lowActivity.value = low || []
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadCharts() {
  try {
    const [trend, behavior, byCourse, byCompetition] = await Promise.all([
      http.get('/admin/stats/trend', { params: { days: days.value } }),
      http.get('/admin/stats/behavior', { params: { days: days.value } }),
      http.get('/admin/stats/by-course', { params: { limit: 10 } }),
      http.get('/admin/stats/by-competition', { params: { limit: 10 } })
    ])
    renderTrend(trend || [])
    renderBehavior(behavior || [])
    renderByCourse(byCourse || [])
    renderByCompetition(byCompetition || [])
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function loadAll() {
  loadOverview()
  loadTables()
  loadCharts()
}

async function exportCsv() {
  exporting.value = true
  try {
    await downloadWithToken('/api/admin/stats/low-activity/export?limit=50', 'low-activity-resources.csv')
    ElMessage.success('导出已开始')
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    exporting.value = false
  }
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

/** 当前已创建的图表实例，统一处理尺寸变化与销毁 */
function activeCharts() {
  return [trendChart, behaviorChart, courseChart, competitionChart].filter(Boolean)
}

function resize() {
  activeCharts().forEach((chart) => chart.resize())
}

onMounted(() => {
  loadAll()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  activeCharts().forEach((chart) => chart.dispose())
  trendChart = null
  behaviorChart = null
  courseChart = null
  competitionChart = null
})
</script>
