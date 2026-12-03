<template>
  <div class="page" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>竞赛备赛专区</span>
            <span class="muted" style="margin-left: 8px">按竞赛分类聚合通知、真题、讲义与获奖案例</span>
          </div>
          <el-input v-model="keyword" placeholder="搜索竞赛名称 / 方向" clearable style="width: 220px" />
        </div>
      </template>

      <el-empty v-if="!filtered.length" description="暂无竞赛分类，请联系管理员在课程目录中维护" :image-size="70" />
      <div v-else class="zone-grid">
        <div v-for="item in filtered" :key="item.id" class="zone-card">
          <div class="zone-head">
            <span class="zone-name">{{ item.name }}</span>
            <el-tag v-if="item.level" size="small" type="warning" effect="plain">{{ item.level }}</el-tag>
          </div>
          <div class="zone-dir muted">课程方向：{{ item.courseDirectionName || '未关联' }}</div>
          <p class="zone-desc">{{ item.description || '暂无竞赛简介' }}</p>
          <div class="zone-stats">
            <div class="zone-stat">
              <div class="zone-num">{{ item.resourceCount || 0 }}</div>
              <div class="zone-label">资料数</div>
            </div>
            <div class="zone-stat">
              <div class="zone-num">{{ item.viewTotal || 0 }}</div>
              <div class="zone-label">浏览</div>
            </div>
            <div class="zone-stat">
              <div class="zone-num">{{ item.downloadTotal || 0 }}</div>
              <div class="zone-label">下载</div>
            </div>
          </div>
          <div class="zone-actions">
            <el-button type="primary" plain size="small" @click="openZone(item)">查看专区</el-button>
            <el-button size="small" @click="goResources(item.id)">查看全部资料</el-button>
          </div>
        </div>
      </div>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="zone.title" size="60%" destroy-on-close>
      <div v-loading="zoneLoading" class="drawer-body">
        <template v-if="zone.detail">
          <div class="drawer-summary">
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="竞赛名称">{{ zone.detail.category?.name }}</el-descriptions-item>
              <el-descriptions-item label="竞赛级别">{{ zone.detail.category?.level || '—' }}</el-descriptions-item>
              <el-descriptions-item label="课程方向">{{ zone.detail.courseDirectionName || '未关联' }}</el-descriptions-item>
              <el-descriptions-item label="资料总数">{{ zone.detail.resourceCount || 0 }}</el-descriptions-item>
              <el-descriptions-item label="浏览总量">{{ zone.detail.viewTotal || 0 }}</el-descriptions-item>
              <el-descriptions-item label="下载总量">{{ zone.detail.downloadTotal || 0 }}</el-descriptions-item>
            </el-descriptions>
            <p class="drawer-desc">{{ zone.detail.category?.description || '暂无竞赛简介' }}</p>

            <div class="breakdown">
              <div class="block-title">资料类别分布</div>
              <div class="tag-list">
                <el-tag
                  v-for="(count, key) in zone.detail.categoryBreakdown || {}"
                  :key="key"
                  :type="count > 0 ? 'success' : 'info'"
                  effect="plain"
                  size="small"
                >
                  {{ categoryLabel(key) }}：{{ count }}
                </el-tag>
              </div>
            </div>
          </div>

          <div class="block-title" style="margin: 18px 0 8px">专区资料</div>
          <el-table :data="zone.detail.resources || []" size="small" border>
            <el-table-column label="资源标题" min-width="220">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="类别" width="110">
              <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
            </el-table-column>
            <el-table-column prop="version" label="版本" width="90">
              <template #default="{ row }">{{ row.version || '—' }}</template>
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

          <div class="drawer-foot">
            <el-button type="primary" @click="goResources(zone.id)">查看该竞赛全部资料</el-button>
          </div>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { categoryLabel } from '../utils/dict'
import { formatDate } from '../utils/format'

const router = useRouter()

const loading = ref(false)
const zones = ref([])
const keyword = ref('')

const drawerVisible = ref(false)
const zoneLoading = ref(false)
const zone = reactive({ id: null, title: '', detail: null })

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return zones.value
  return zones.value.filter((item) =>
    [item.name, item.level, item.courseDirectionName, item.description]
      .filter(Boolean)
      .some((text) => String(text).toLowerCase().includes(kw))
  )
})

async function load() {
  loading.value = true
  try {
    zones.value = (await http.get('/competitions')) || []
  } catch (e) {
    zones.value = []
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function openZone(item) {
  zone.id = item.id
  zone.title = item.name
  zone.detail = null
  drawerVisible.value = true
  zoneLoading.value = true
  try {
    zone.detail = await http.get(`/competitions/${item.id}`)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    zoneLoading.value = false
  }
}

function goResources(id) {
  drawerVisible.value = false
  router.push({ path: '/resources', query: { competitionCategoryId: id, type: 'COMPETITION' } })
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

onMounted(load)
</script>

<style scoped>
.zone-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.zone-card {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: #fff;
  transition: all 0.15s;
}

.zone-card:hover {
  border-color: #409eff;
  box-shadow: 0 2px 12px rgba(64, 158, 255, 0.12);
}

.zone-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.zone-name {
  font-size: 15px;
  font-weight: 600;
}

.zone-dir {
  margin-top: -4px;
}

.zone-desc {
  margin: 0;
  color: #606266;
  font-size: 13px;
  line-height: 1.6;
  min-height: 42px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.zone-stats {
  display: flex;
  gap: 8px;
  background: #f7f9fc;
  border-radius: 6px;
  padding: 10px 0;
}

.zone-stat {
  flex: 1;
  text-align: center;
}

.zone-num {
  font-size: 16px;
  font-weight: 700;
}

.zone-label {
  font-size: 12px;
  color: #909399;
}

.zone-actions {
  display: flex;
  gap: 8px;
}

.drawer-body {
  min-height: 200px;
}

.drawer-desc {
  margin: 12px 0 0;
  color: #606266;
  line-height: 1.7;
  font-size: 13px;
}

.block-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 8px;
}

.breakdown {
  margin-top: 16px;
}

.drawer-foot {
  margin-top: 16px;
  text-align: right;
}
</style>
