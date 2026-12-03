<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>外部学习链接</span>
            <span class="muted" style="margin-left: 8px">只保存链接与标签，不抓取第三方站点内容</span>
          </div>
          <el-button type="primary" @click="openDialog">提交链接</el-button>
        </div>
      </template>

      <el-tabs v-model="activeTab" @tab-change="onTabChange">
        <el-tab-pane label="全部链接" name="all">
          <div class="toolbar gap-bottom">
            <el-input
              v-model="keyword"
              placeholder="搜索标题 / 标签"
              clearable
              style="width: 260px"
              @keyup.enter="loadAll"
              @clear="loadAll"
            />
            <el-button type="primary" @click="loadAll">搜索</el-button>
            <span class="muted">共 {{ list.length }} 条</span>
          </div>

          <el-table v-loading="loading" :data="list" stripe border>
            <el-table-column label="标题" min-width="240">
              <template #default="{ row }">
                <el-link type="primary" :href="row.url" target="_blank" rel="noopener" underline="never">
                  {{ row.title }}
                </el-link>
                <div class="muted url-text">{{ row.url }}</div>
              </template>
            </el-table-column>
            <el-table-column label="标签" min-width="160">
              <template #default="{ row }">
                <div v-if="splitTags(row.tags).length" class="tag-list">
                  <el-tag v-for="tag in splitTags(row.tags)" :key="tag" size="small" type="info" effect="plain">{{ tag }}</el-tag>
                </div>
                <span v-else class="muted">—</span>
              </template>
            </el-table-column>
            <el-table-column prop="description" label="说明" min-width="200">
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </el-table-column>
            <el-table-column label="收藏" width="90">
              <template #default="{ row }">{{ row.favoriteCount || 0 }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="toggleFavorite(row)">
                  {{ favoriteIds.has(row.id) ? '取消收藏' : '收藏' }}
                </el-button>
                <el-button link type="primary" @click="openLink(row)">访问</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="我提交的" name="mine">
          <div class="toolbar gap-bottom">
            <span class="muted">共 {{ mine.length }} 条，审核通过后才会出现在全部链接中</span>
            <el-button @click="loadMine">刷新</el-button>
          </div>

          <el-table v-loading="mineLoading" :data="mine" stripe border>
            <el-table-column label="标题" min-width="220">
              <template #default="{ row }">
                <el-link type="primary" :href="row.url" target="_blank" rel="noopener" underline="never">
                  {{ row.title }}
                </el-link>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="linkStatusTag(row.status)" effect="plain">{{ linkStatusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="审核备注" min-width="180">
              <template #default="{ row }">{{ row.auditRemark || '—' }}</template>
            </el-table-column>
            <el-table-column label="标签" min-width="140">
              <template #default="{ row }">{{ row.tags || '—' }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="150">
              <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="danger" @click="remove(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="dialogVisible" title="提交学习链接" width="520px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" placeholder="如：LeetCode 官方题解" maxlength="200" />
        </el-form-item>
        <el-form-item label="链接" prop="url">
          <el-input v-model="form.url" placeholder="https://..." maxlength="500" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" placeholder="逗号分隔，如 算法,刷题" maxlength="300" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'
import { linkStatusLabel, linkStatusTag, splitTags } from '../utils/dict'
import { formatDate, readUser } from '../utils/format'

const activeTab = ref('all')
const keyword = ref('')

const list = ref([])
const loading = ref(false)
const favoriteIds = ref(new Set())

const mine = ref([])
const mineLoading = ref(false)

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const form = reactive({ title: '', url: '', tags: '', description: '' })

const rules = {
  title: [{ required: true, message: '请填写链接标题', trigger: 'blur' }],
  url: [
    { required: true, message: '请填写链接地址', trigger: 'blur' },
    { pattern: /^https?:\/\/.+/, message: '链接需以 http:// 或 https:// 开头', trigger: 'blur' }
  ]
}

async function loadAll() {
  loading.value = true
  try {
    const params = keyword.value ? { keyword: keyword.value } : {}
    list.value = (await http.get('/links', { params })) || []
  } catch (e) {
    list.value = []
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadMine() {
  mineLoading.value = true
  try {
    mine.value = (await http.get('/links/mine')) || []
  } catch (e) {
    mine.value = []
    ElMessage.error(e.message)
  } finally {
    mineLoading.value = false
  }
}

function onTabChange(name) {
  if (name === 'mine') {
    loadMine()
  } else {
    loadAll()
  }
}

async function toggleFavorite(row) {
  try {
    const data = await http.post(`/links/${row.id}/favorite`)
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

function openLink(row) {
  window.open(row.url, '_blank', 'noopener')
}

function openDialog() {
  dialogVisible.value = true
}

function loadFavoriteIds() {
  http.get('/me/favorites/links')
    .then((list) => {
      favoriteIds.value = new Set((list || []).map((item) => item.link?.id).filter(Boolean))
    })
    .catch(() => {})
}

function resetForm() {
  form.title = ''
  form.url = ''
  form.tags = ''
  form.description = ''
  formRef.value?.clearValidate()
}

async function submit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await http.post('/links', { ...form })
    const user = readUser()
    const isStudent = !user || user.role === 'STUDENT'
    ElMessage.success(isStudent ? '已提交，等待管理员审核' : '提交成功，等待审核')
    dialogVisible.value = false
    if (activeTab.value === 'mine') loadMine()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除链接「${row.title}」吗？`, '删除链接', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await http.delete(`/links/${row.id}`)
    ElMessage.success('已删除')
    loadMine()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  loadAll()
  loadFavoriteIds()
})
</script>

<style scoped>
.url-text {
  margin-top: 2px;
  word-break: break-all;
}
</style>
