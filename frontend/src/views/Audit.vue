<template>
  <div class="page">
    <el-card>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="资源审核" name="resources">
          <el-form class="toolbar gap-bottom" inline @submit.prevent="searchResources">
            <el-form-item label="审核状态">
              <el-select v-model="resourceQuery.auditStatus" clearable placeholder="全部" style="width: 140px">
                <el-option v-for="item in AUDIT_STATUS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="关键词">
              <el-input
                v-model="resourceQuery.keyword"
                placeholder="标题 / 标签"
                clearable
                style="width: 200px"
                @keyup.enter="searchResources"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="searchResources">查询</el-button>
              <el-button @click="resetResources">重置</el-button>
            </el-form-item>
          </el-form>

          <el-table v-loading="loading.resources" :data="resources" stripe border>
            <el-table-column label="资源标题" min-width="220">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.id)">{{ row.title }}</el-link>
                <div class="muted">{{ categoryLabel(row.category) }} · {{ resourceTypeLabel(row.type) }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="tags" label="标签" min-width="140">
              <template #default="{ row }">{{ row.tags || '—' }}</template>
            </el-table-column>
            <el-table-column label="上传者" width="100">
              <template #default="{ row }">#{{ row.uploaderId }}</template>
            </el-table-column>
            <el-table-column label="审核" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="auditStatusTag(row.auditStatus)" effect="plain">
                  {{ auditStatusLabel(row.auditStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="上架" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="shelfStatusTag(row.shelfStatus)" effect="plain">
                  {{ shelfStatusLabel(row.shelfStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="上传时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="260" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="checkSimilar(row)">查重</el-button>
                <el-button v-if="row.auditStatus === 'PENDING'" link type="success" @click="auditResource(row, 'APPROVE')">
                  通过
                </el-button>
                <el-button v-if="row.auditStatus === 'PENDING'" link type="danger" @click="auditResource(row, 'REJECT')">
                  驳回
                </el-button>
                <el-button
                  v-if="row.auditStatus === 'APPROVED'"
                  link
                  type="warning"
                  @click="toggleShelf(row)"
                >
                  {{ row.shelfStatus === 'ON' ? '下架' : '上架' }}
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            class="pager"
            layout="total, sizes, prev, pager, next"
            :total="resourceTotal"
            :page-sizes="[10, 20, 50]"
            :page-size="resourceQuery.size"
            :current-page="resourceQuery.page"
            @current-change="onResourcePage"
            @size-change="onResourceSize"
          />
        </el-tab-pane>

        <el-tab-pane label="外链审核" name="links">
          <el-form class="toolbar gap-bottom" inline @submit.prevent="searchLinks">
            <el-form-item label="审核状态">
              <el-select v-model="linkQuery.status" clearable placeholder="全部" style="width: 140px">
                <el-option v-for="item in LINK_STATUS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="关键词">
              <el-input
                v-model="linkQuery.keyword"
                placeholder="标题 / 标签"
                clearable
                style="width: 200px"
                @keyup.enter="searchLinks"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="searchLinks">查询</el-button>
              <el-button @click="resetLinks">重置</el-button>
            </el-form-item>
          </el-form>

          <el-table v-loading="loading.links" :data="links" stripe border>
            <el-table-column label="标题" min-width="220">
              <template #default="{ row }">
                <el-link type="primary" :href="row.url" target="_blank" rel="noopener" underline="never">
                  {{ row.title }}
                </el-link>
                <div class="muted url-text">{{ row.url }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="tags" label="标签" min-width="140">
              <template #default="{ row }">{{ row.tags || '—' }}</template>
            </el-table-column>
            <el-table-column label="提交者" width="100">
              <template #default="{ row }">#{{ row.submitterId }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="linkStatusTag(row.status)" effect="plain">{{ linkStatusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审核备注" min-width="160">
              <template #default="{ row }">{{ row.auditRemark || '—' }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="180" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 'PENDING'" link type="success" @click="auditLink(row, 'APPROVE')">通过</el-button>
                <el-button v-if="row.status === 'PENDING'" link type="danger" @click="auditLink(row, 'REJECT')">驳回</el-button>
                <el-button link type="danger" @click="removeLink(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            class="pager"
            layout="total, sizes, prev, pager, next"
            :total="linkTotal"
            :page-sizes="[10, 20, 50]"
            :page-size="linkQuery.size"
            :current-page="linkQuery.page"
            @current-change="onLinkPage"
            @size-change="onLinkSize"
          />
        </el-tab-pane>

        <el-tab-pane label="查重工具" name="similar">
          <el-form class="toolbar gap-bottom" inline @submit.prevent="runHint">
            <el-form-item label="标题">
              <el-input v-model="hintForm.title" placeholder="输入待查资源标题" style="width: 240px" />
            </el-form-item>
            <el-form-item label="标签">
              <el-input v-model="hintForm.tags" placeholder="逗号分隔" style="width: 200px" />
            </el-form-item>
            <el-form-item label="类型">
              <el-select v-model="hintForm.type" clearable placeholder="全部" style="width: 130px">
                <el-option v-for="item in RESOURCE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="hintLoading" @click="runHint">开始查重</el-button>
            </el-form-item>
          </el-form>

          <el-empty v-if="!hintHits.length" description="输入标题后点击查重，查看疑似重复资源" :image-size="70" />
          <el-table v-else :data="hintHits" border stripe>
            <el-table-column label="已有资源" min-width="260">
              <template #default="{ row }">
                <el-link type="primary" underline="never" @click="goDetail(row.resourceId)">{{ row.title }}</el-link>
              </template>
            </el-table-column>
            <el-table-column label="相似度" width="110">
              <template #default="{ row }">{{ formatScore(row.score) }}</template>
            </el-table-column>
            <el-table-column prop="reason" label="判断依据" min-width="240" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="similarVisible" title="疑似重复资源" width="640px">
      <el-empty v-if="!similarHits.length" description="未发现相似资源" :image-size="70" />
      <el-table v-else :data="similarHits" size="small" border>
        <el-table-column label="资源" min-width="240">
          <template #default="{ row }">
            <el-link type="primary" underline="never" @click="goDetail(row.resourceId)">{{ row.title }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="相似度" width="100">
          <template #default="{ row }">{{ formatScore(row.score) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="判断依据" min-width="220" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'
import {
  AUDIT_STATUS,
  LINK_STATUS,
  RESOURCE_TYPES,
  auditStatusLabel,
  auditStatusTag,
  categoryLabel,
  linkStatusLabel,
  linkStatusTag,
  resourceTypeLabel,
  shelfStatusLabel,
  shelfStatusTag
} from '../utils/dict'
import { formatDate, formatScore } from '../utils/format'

const router = useRouter()

const activeTab = ref('resources')
const loading = reactive({ resources: false, links: false })

const resources = ref([])
const resourceTotal = ref(0)
const resourceQuery = reactive({ auditStatus: 'PENDING', keyword: '', page: 1, size: 10 })

const links = ref([])
const linkTotal = ref(0)
const linkQuery = reactive({ status: 'PENDING', keyword: '', page: 1, size: 10 })

const similarVisible = ref(false)
const similarHits = ref([])

const hintForm = reactive({ title: '', tags: '', type: '' })
const hintHits = ref([])
const hintLoading = ref(false)

async function loadResources() {
  loading.resources = true
  try {
    const params = { page: resourceQuery.page, size: resourceQuery.size }
    if (resourceQuery.auditStatus) params.auditStatus = resourceQuery.auditStatus
    if (resourceQuery.keyword) params.keyword = resourceQuery.keyword
    const data = await http.get('/admin/resources', { params })
    resources.value = data.records || []
    resourceTotal.value = data.total || 0
  } catch (e) {
    resources.value = []
    resourceTotal.value = 0
    ElMessage.error(e.message)
  } finally {
    loading.resources = false
  }
}

function searchResources() {
  resourceQuery.page = 1
  loadResources()
}

function resetResources() {
  resourceQuery.auditStatus = ''
  resourceQuery.keyword = ''
  resourceQuery.page = 1
  loadResources()
}

function onResourcePage(page) {
  resourceQuery.page = page
  loadResources()
}

function onResourceSize(size) {
  resourceQuery.size = size
  resourceQuery.page = 1
  loadResources()
}

async function auditResource(row, action) {
  let remark = ''
  try {
    const result = await ElMessageBox.prompt(
      action === 'APPROVE' ? '通过审核备注（可留空）' : '请填写驳回原因',
      action === 'APPROVE' ? '通过审核' : '驳回资源',
      {
        inputPlaceholder: '如：与已有资源重复 / 版权说明不清',
        inputValidator: (value) => {
          if (action === 'REJECT' && (!value || !value.trim())) return '驳回需要填写原因'
          return true
        }
      }
    )
    remark = result.value || ''
  } catch (e) {
    return
  }
  try {
    await http.post(`/admin/resources/${row.id}/audit`, { action, remark })
    ElMessage.success(action === 'APPROVE' ? '已通过审核' : '已驳回')
    loadResources()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function toggleShelf(row) {
  const on = row.shelfStatus !== 'ON'
  try {
    await http.post(`/admin/resources/${row.id}/shelf`, null, { params: { on } })
    ElMessage.success(on ? '已上架' : '已下架')
    loadResources()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function checkSimilar(row) {
  try {
    similarHits.value = (await http.get(`/admin/resources/${row.id}/similar`, { params: { limit: 5 } })) || []
    similarVisible.value = true
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function loadLinks() {
  loading.links = true
  try {
    const params = { page: linkQuery.page, size: linkQuery.size }
    if (linkQuery.status) params.status = linkQuery.status
    if (linkQuery.keyword) params.keyword = linkQuery.keyword
    const data = await http.get('/admin/links', { params })
    links.value = data.records || []
    linkTotal.value = data.total || 0
  } catch (e) {
    links.value = []
    linkTotal.value = 0
    ElMessage.error(e.message)
  } finally {
    loading.links = false
  }
}

function searchLinks() {
  linkQuery.page = 1
  loadLinks()
}

function resetLinks() {
  linkQuery.status = ''
  linkQuery.keyword = ''
  linkQuery.page = 1
  loadLinks()
}

function onLinkPage(page) {
  linkQuery.page = page
  loadLinks()
}

function onLinkSize(size) {
  linkQuery.size = size
  linkQuery.page = 1
  loadLinks()
}

async function auditLink(row, action) {
  let remark = ''
  try {
    const result = await ElMessageBox.prompt(
      action === 'APPROVE' ? '通过备注（可留空）' : '请填写驳回原因',
      action === 'APPROVE' ? '通过外链' : '驳回外链',
      {
        inputValidator: (value) => {
          if (action === 'REJECT' && (!value || !value.trim())) return '驳回需要填写原因'
          return true
        }
      }
    )
    remark = result.value || ''
  } catch (e) {
    return
  }
  try {
    await http.post(`/admin/links/${row.id}/audit`, { action, remark })
    ElMessage.success(action === 'APPROVE' ? '已通过' : '已驳回')
    loadLinks()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function removeLink(row) {
  try {
    await ElMessageBox.confirm(`确定删除外链「${row.title}」吗？`, '删除外链', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await http.delete(`/admin/links/${row.id}`)
    ElMessage.success('已删除')
    loadLinks()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function runHint() {
  if (!hintForm.title.trim()) {
    ElMessage.warning('请输入待查重标题')
    return
  }
  hintLoading.value = true
  try {
    hintHits.value = (await http.get('/resources/similar-hint', {
      params: { title: hintForm.title.trim(), tags: hintForm.tags, type: hintForm.type || undefined, limit: 5 }
    })) || []
    if (!hintHits.value.length) ElMessage.info('未发现疑似重复资源')
  } catch (e) {
    hintHits.value = []
    ElMessage.error(e.message)
  } finally {
    hintLoading.value = false
  }
}

function goDetail(id) {
  router.push(`/resources/${id}`)
}

onMounted(() => {
  loadResources()
  loadLinks()
})
</script>

<style scoped>
.url-text {
  margin-top: 2px;
  word-break: break-all;
}
</style>
