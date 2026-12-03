<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <span>资源上传</span>
          <el-button v-if="isTeacherOrAdmin" link type="primary" @click="goMyUploads">我的资源 / 上传记录</el-button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" class="upload-form">
        <el-form-item label="资源类型">
          <el-radio-group v-model="form.type" @change="onTypeChange">
            <el-radio-button value="TEACHING">教学资源</el-radio-button>
            <el-radio-button value="COMPETITION">竞赛资料</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="form.type === 'TEACHING'" label="所属课程" prop="courseId">
          <el-select v-model="form.courseId" filterable clearable placeholder="请选择课程" style="width: 320px" @change="onCourseChange">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item v-if="form.type === 'TEACHING'" label="所属章节">
          <el-select
            v-model="form.chapterId"
            filterable
            clearable
            :disabled="!form.courseId"
            :placeholder="form.courseId ? '可选，未选择则归入课程' : '请先选择课程'"
            style="width: 320px"
          >
            <el-option v-for="c in chapters" :key="c.id" :label="c.title" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item v-if="form.type === 'COMPETITION'" label="所属竞赛" prop="competitionCategoryId">
          <el-select v-model="form.competitionCategoryId" filterable clearable placeholder="请选择竞赛" style="width: 320px">
            <el-option v-for="c in competitions" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="资源类别" prop="category">
          <el-select v-model="form.category" placeholder="请选择类别" style="width: 320px">
            <el-option v-for="item in CATEGORIES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="资源标题">
          <el-input v-model="form.title" placeholder="不填则使用文件名" style="width: 320px" clearable />
          <span class="tip">输入 2 个字以上会自动查重</span>
        </el-form-item>

        <el-form-item label="版本">
          <el-input v-model="form.version" placeholder="如 v1.0 / 2026 春季" style="width: 320px" />
        </el-form-item>

        <el-form-item label="标签">
          <el-input v-model="form.tags" placeholder="逗号分隔，如 Spring Boot,拦截器,权限" style="width: 320px" />
        </el-form-item>

        <el-form-item label="资源说明">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>

        <el-form-item label="上传文件">
          <el-upload
            v-model:file-list="fileList"
            :auto-upload="false"
            multiple
            class="uploader"
          >
            <el-button type="primary" plain>选择文件</el-button>
            <template #tip>
              <div class="tip">
                支持多选批量上传；多个文件会按批次提交，扩展名白名单由后端配置决定。
              </div>
            </template>
          </el-upload>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="loading" @click="submit">提交审核</el-button>
          <el-button :disabled="loading" @click="resetForm">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-if="similarHits.length">
      <template #header>
        <div class="card-head">
          <span>疑似重复资源提醒</span>
          <span class="muted">可忽略并继续提交，管理员审核时会再次查重</span>
        </div>
      </template>
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="检测到与你填写的标题/标签高度相似的资源，请确认是否重复上传"
        class="gap-bottom"
      />
      <el-table :data="similarHits" size="small">
        <el-table-column prop="title" label="已有资源" min-width="240" />
        <el-table-column label="相似度" width="110">
          <template #default="{ row }">{{ formatScore(row.score) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="判断依据" min-width="220" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { CATEGORIES } from '../utils/dict'
import { formatScore, hasRole } from '../utils/format'

const router = useRouter()
const route = useRoute()

const formRef = ref(null)
const loading = ref(false)
const fileList = ref([])
const courses = ref([])
const competitions = ref([])
const chapters = ref([])
const similarHits = ref([])
let hintTimer = null

const isTeacherOrAdmin = computed(() => hasRole('TEACHER', 'ADMIN'))

const form = reactive({
  type: 'TEACHING',
  category: 'COURSEWARE',
  courseId: null,
  chapterId: null,
  competitionCategoryId: null,
  title: '',
  version: '',
  tags: '',
  description: ''
})

const rules = {
  category: [{ required: true, message: '请选择资源类别', trigger: 'change' }],
  courseId: [{ required: true, message: '教学资源必须关联课程', trigger: 'change' }],
  competitionCategoryId: [{ required: true, message: '竞赛资料必须关联竞赛', trigger: 'change' }]
}

function onTypeChange() {
  if (form.type === 'COMPETITION') {
    form.courseId = null
    form.chapterId = null
    chapters.value = []
  } else {
    form.competitionCategoryId = null
  }
  resetHint()
}

function loadChapters(courseId) {
  chapters.value = []
  if (!courseId) return Promise.resolve()
  return http.get(`/catalog/courses/${courseId}/chapters`)
    .then((data) => { chapters.value = data || [] })
    .catch(() => { chapters.value = [] })
}

function onCourseChange(courseId) {
  form.chapterId = null
  loadChapters(courseId)
}

function resetHint() {
  similarHits.value = []
}

async function checkSimilar() {
  const title = (form.title || '').trim()
  if (title.length < 2) {
    resetHint()
    return
  }
  try {
    const hits = await http.get('/resources/similar-hint', {
      params: { title, tags: form.tags, type: form.type, limit: 5 }
    })
    similarHits.value = hits || []
  } catch (e) {
    similarHits.value = []
  }
}

watch(
  () => [form.title, form.tags, form.type],
  () => {
    if (hintTimer) clearTimeout(hintTimer)
    hintTimer = setTimeout(checkSimilar, 500)
  }
)

function resetForm() {
  fileList.value = []
  form.title = ''
  form.version = ''
  form.tags = ''
  form.description = ''
  resetHint()
}

async function submit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const files = fileList.value.map((file) => file.raw).filter(Boolean)
  if (!files.length) {
    ElMessage.warning('请至少选择一个文件')
    return
  }

  const data = new FormData()
  const batch = files.length > 1
  files.forEach((file) => data.append(batch ? 'files' : 'file', file))
  data.append('type', form.type)
  data.append('category', form.category)
  if (form.title.trim()) data.append('title', form.title.trim())
  if (form.version) data.append('version', form.version)
  if (form.tags) data.append('tags', form.tags)
  if (form.description) data.append('description', form.description)
  if (form.type === 'TEACHING') {
    data.append('courseId', form.courseId)
    if (form.chapterId) data.append('chapterId', form.chapterId)
  } else {
    data.append('competitionCategoryId', form.competitionCategoryId)
  }

  loading.value = true
  try {
    await http.post(batch ? '/resources/batch' : '/resources', data)
    ElMessage.success(`已提交 ${files.length} 个文件，等待管理员审核`)
    resetForm()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

function goMyUploads() {
  router.push({ path: '/favorites', query: { tab: 'uploads' } })
}

async function applyQueryDefaults() {
  const courseId = route.query.courseId ? Number(route.query.courseId) : null
  if (!courseId) return
  form.type = 'TEACHING'
  form.competitionCategoryId = null
  form.courseId = courseId
  form.chapterId = null
  await loadChapters(courseId)
  const chapterId = route.query.chapterId ? Number(route.query.chapterId) : null
  if (chapterId && chapters.value.some((item) => item.id === chapterId)) {
    form.chapterId = chapterId
  }
}

onMounted(async () => {
  try {
    courses.value = (await http.get('/catalog/courses')) || []
  } catch (e) {
    courses.value = []
  }
  http.get('/catalog/competitions').then((data) => { competitions.value = data || [] }).catch(() => {})
  applyQueryDefaults()
})

onBeforeUnmount(() => {
  if (hintTimer) clearTimeout(hintTimer)
})
</script>

<style scoped>
.upload-form {
  max-width: 780px;
}

.uploader {
  width: 100%;
}

.tip {
  font-size: 12px;
  color: #909399;
  margin-left: 8px;
  line-height: 1.6;
}
</style>
