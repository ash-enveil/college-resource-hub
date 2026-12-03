<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <div>
            <span>课程目录维护</span>
            <span class="muted" style="margin-left: 8px">专业方向 → 课程 → 章节 → 学期开课，以及竞赛分类</span>
          </div>
          <el-button @click="reloadAll">刷新</el-button>
        </div>
      </template>

      <el-tabs v-model="activeTab">
        <el-tab-pane v-if="isAdmin" label="专业方向" name="specialties">
          <div class="toolbar gap-bottom">
            <el-button type="primary" @click="openSpecialty()">新增专业方向</el-button>
            <span class="muted">共 {{ specialties.length }} 个</span>
          </div>
          <el-table :data="specialties" v-loading="loading.specialties" stripe border>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="name" label="专业名称" min-width="160" />
            <el-table-column prop="code" label="专业代码" width="120">
              <template #default="{ row }">{{ row.code || '—' }}</template>
            </el-table-column>
            <el-table-column prop="description" label="简介" min-width="240">
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openSpecialty(row)">编辑</el-button>
                <el-button link type="danger" @click="removeItem('specialty', row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane v-if="isAdmin" label="课程" name="courses">
          <div class="toolbar gap-bottom">
            <el-button type="primary" @click="openCourse()">新增课程</el-button>
            <span class="muted">共 {{ courses.length }} 门</span>
          </div>
          <el-table :data="courses" v-loading="loading.courses" stripe border>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="name" label="课程名称" min-width="180" />
            <el-table-column prop="code" label="课程代码" width="120">
              <template #default="{ row }">{{ row.code || '—' }}</template>
            </el-table-column>
            <el-table-column label="所属专业" width="150">
              <template #default="{ row }">{{ specialtyName(row.specialtyId) }}</template>
            </el-table-column>
            <el-table-column label="学分" width="80">
              <template #default="{ row }">{{ row.credit ?? '—' }}</template>
            </el-table-column>
            <el-table-column prop="description" label="简介" min-width="220">
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openCourse(row)">编辑</el-button>
                <el-button link type="danger" @click="removeItem('course', row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="章节" name="chapters">
          <div class="toolbar gap-bottom">
            <span>课程：</span>
            <el-select v-model="chapterCourseId" filterable placeholder="请选择课程" style="width: 260px" @change="loadChapters">
              <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
            <el-button type="primary" :disabled="!chapterCourseId" @click="openChapter()">新增章节</el-button>
            <span class="muted">共 {{ chapters.length }} 章</span>
          </div>
          <el-table :data="chapters" v-loading="loading.chapters" stripe border>
            <el-table-column prop="sortNo" label="序号" width="80">
              <template #default="{ row }">{{ row.sortNo ?? '—' }}</template>
            </el-table-column>
            <el-table-column prop="title" label="章节标题" min-width="220" />
            <el-table-column prop="description" label="说明" min-width="260">
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openChapter(row)">编辑</el-button>
                <el-button link type="danger" @click="removeItem('chapter', row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!chapterCourseId" description="请先选择课程" :image-size="60" />
        </el-tab-pane>

        <el-tab-pane v-if="isAdmin" label="学期开课" name="offerings">
          <div class="toolbar gap-bottom">
            <el-button type="primary" @click="openOffering()">新增开课</el-button>
            <span class="muted">共 {{ offerings.length }} 条</span>
          </div>
          <el-table :data="offerings" v-loading="loading.offerings" stripe border>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column label="课程" min-width="180">
              <template #default="{ row }">{{ courseName(row.courseId) }}</template>
            </el-table-column>
            <el-table-column prop="semester" label="学期" width="140" />
            <el-table-column prop="className" label="班级" width="140">
              <template #default="{ row }">{{ row.className || '—' }}</template>
            </el-table-column>
            <el-table-column label="授课教师" width="130">
              <template #default="{ row }">{{ teacherName(row.teacherId) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'OPEN' ? 'success' : 'info'" effect="plain">
                  {{ offeringStatusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openOffering(row)">编辑</el-button>
                <el-button link type="danger" @click="removeItem('offering', row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="竞赛分类" name="competitions">
          <div class="toolbar gap-bottom">
            <el-button type="primary" @click="openCompetition()">新增竞赛分类</el-button>
            <span class="muted">共 {{ competitions.length }} 项</span>
          </div>
          <el-table :data="competitions" v-loading="loading.competitions" stripe border>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="name" label="竞赛名称" min-width="200" />
            <el-table-column prop="level" label="级别" width="110">
              <template #default="{ row }">{{ row.level || '—' }}</template>
            </el-table-column>
            <el-table-column label="课程方向" width="160">
              <template #default="{ row }">{{ courseName(row.courseDirectionId) }}</template>
            </el-table-column>
            <el-table-column prop="description" label="简介" min-width="240">
              <template #default="{ row }">{{ row.description || '—' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openCompetition(row)">编辑</el-button>
                <el-button link type="danger" @click="removeItem('competition', row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 专业方向 -->
    <el-dialog v-model="dialogs.specialty" :title="editing.specialty ? '编辑专业方向' : '新增专业方向'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="forms.specialty.name" maxlength="100" placeholder="如：软件工程" />
        </el-form-item>
        <el-form-item label="代码">
          <el-input v-model="forms.specialty.code" maxlength="32" placeholder="如：SE" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="forms.specialty.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogs.specialty = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSpecialty">保存</el-button>
      </template>
    </el-dialog>

    <!-- 课程 -->
    <el-dialog v-model="dialogs.course" :title="editing.course ? '编辑课程' : '新增课程'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="所属专业" required>
          <el-select v-model="forms.course.specialtyId" placeholder="请选择专业" style="width: 100%">
            <el-option v-for="s in specialties" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程名称" required>
          <el-input v-model="forms.course.name" maxlength="150" />
        </el-form-item>
        <el-form-item label="课程代码">
          <el-input v-model="forms.course.code" maxlength="32" />
        </el-form-item>
        <el-form-item label="学分">
          <el-input-number v-model="forms.course.credit" :min="0" :max="20" :precision="1" :step="0.5" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="forms.course.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogs.course = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCourse">保存</el-button>
      </template>
    </el-dialog>

    <!-- 章节 -->
    <el-dialog v-model="dialogs.chapter" :title="editing.chapter ? '编辑章节' : '新增章节'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="所属课程" required>
          <el-select v-model="forms.chapter.courseId" filterable placeholder="请选择课程" style="width: 100%">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="章节标题" required>
          <el-input v-model="forms.chapter.title" maxlength="150" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="forms.chapter.sortNo" :min="1" :max="999" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="forms.chapter.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogs.chapter = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveChapter">保存</el-button>
      </template>
    </el-dialog>

    <!-- 学期开课 -->
    <el-dialog v-model="dialogs.offering" :title="editing.offering ? '编辑开课' : '新增开课'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="课程" required>
          <el-select v-model="forms.offering.courseId" filterable placeholder="请选择课程" style="width: 100%">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="学期" required>
          <el-input v-model="forms.offering.semester" maxlength="32" placeholder="如：2026-2027-1" />
        </el-form-item>
        <el-form-item label="班级">
          <el-input v-model="forms.offering.className" maxlength="64" placeholder="如：软工2201" />
        </el-form-item>
        <el-form-item label="授课教师">
          <el-select v-model="forms.offering.teacherId" filterable clearable placeholder="请选择教师" style="width: 100%">
            <el-option v-for="t in teachers" :key="t.id" :label="`${t.realName}（${t.username}）`" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="forms.offering.status" style="width: 100%">
            <el-option v-for="s in OFFERING_STATUS" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogs.offering = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveOffering">保存</el-button>
      </template>
    </el-dialog>

    <!-- 竞赛分类 -->
    <el-dialog v-model="dialogs.competition" :title="editing.competition ? '编辑竞赛分类' : '新增竞赛分类'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="竞赛名称" required>
          <el-input v-model="forms.competition.name" maxlength="150" />
        </el-form-item>
        <el-form-item label="级别">
          <el-select v-model="forms.competition.level" filterable allow-create clearable placeholder="如：国家级" style="width: 100%">
            <el-option v-for="level in COMPETITION_LEVELS" :key="level" :label="level" :value="level" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程方向">
          <el-select v-model="forms.competition.courseDirectionId" filterable clearable placeholder="请选择课程" style="width: 100%">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="forms.competition.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogs.competition = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCompetition">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRoute } from 'vue-router'
import http from '../api/http'
import { COMPETITION_LEVELS, OFFERING_STATUS, offeringStatusLabel } from '../utils/dict'
import { readUser } from '../utils/format'

const route = useRoute()
const isAdmin = computed(() => readUser()?.role === 'ADMIN')
const activeTab = ref(route.query.tab === 'competitions' || !isAdmin.value ? 'competitions' : 'specialties')
const saving = ref(false)
const loading = reactive({ specialties: false, courses: false, chapters: false, offerings: false, competitions: false })

const specialties = ref([])
const courses = ref([])
const competitions = ref([])
const offerings = ref([])
const chapters = ref([])
const chapterCourseId = ref(null)
const teachers = ref([])

const dialogs = reactive({ specialty: false, course: false, chapter: false, offering: false, competition: false })
const editing = reactive({ specialty: null, course: null, chapter: null, offering: null, competition: null })

const forms = reactive({
  specialty: { name: '', code: '', description: '' },
  course: { specialtyId: null, name: '', code: '', description: '', credit: 2 },
  chapter: { courseId: null, title: '', sortNo: 1, description: '' },
  offering: { courseId: null, semester: '', className: '', teacherId: null, status: 'OPEN' },
  competition: { name: '', level: '', courseDirectionId: null, description: '' }
})

function specialtyName(id) {
  const hit = specialties.value.find((item) => item.id === id)
  return hit ? hit.name : '—'
}

function courseName(id) {
  const hit = courses.value.find((item) => item.id === id)
  return hit ? hit.name : '—'
}

function teacherName(id) {
  const hit = teachers.value.find((item) => item.id === id)
  return hit ? hit.realName : (id ? `#${id}` : '—')
}

async function loadSpecialties() {
  loading.specialties = true
  try {
    specialties.value = (await http.get('/catalog/specialties')) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.specialties = false
  }
}

async function loadCourses() {
  loading.courses = true
  try {
    courses.value = (await http.get('/catalog/courses')) || []
    if (!chapterCourseId.value && courses.value.length) {
      chapterCourseId.value = courses.value[0].id
      loadChapters()
    }
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.courses = false
  }
}

async function loadCompetitions() {
  loading.competitions = true
  try {
    competitions.value = (await http.get('/catalog/competitions')) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.competitions = false
  }
}

async function loadOfferings() {
  loading.offerings = true
  try {
    offerings.value = (await http.get('/catalog/offerings')) || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.offerings = false
  }
}

async function loadChapters() {
  if (!chapterCourseId.value) {
    chapters.value = []
    return
  }
  loading.chapters = true
  try {
    chapters.value = (await http.get(`/catalog/courses/${chapterCourseId.value}/chapters`)) || []
  } catch (e) {
    chapters.value = []
    ElMessage.error(e.message)
  } finally {
    loading.chapters = false
  }
}

function loadTeachers() {
  http.get('/admin/users', { params: { role: 'TEACHER', page: 1, size: 100 } })
    .then((data) => { teachers.value = data.records || [] })
    .catch(() => { teachers.value = [] })
}

function reloadAll() {
  loadSpecialties()
  loadCourses()
  loadCompetitions()
  loadOfferings()
  if (chapterCourseId.value) loadChapters()
}

function openSpecialty(row) {
  editing.specialty = row || null
  forms.specialty.name = row?.name || ''
  forms.specialty.code = row?.code || ''
  forms.specialty.description = row?.description || ''
  dialogs.specialty = true
}

function openCourse(row) {
  editing.course = row || null
  forms.course.specialtyId = row?.specialtyId ?? null
  forms.course.name = row?.name || ''
  forms.course.code = row?.code || ''
  forms.course.description = row?.description || ''
  forms.course.credit = row?.credit ?? 2
  dialogs.course = true
}

function openChapter(row) {
  editing.chapter = row || null
  forms.chapter.courseId = row?.courseId ?? chapterCourseId.value
  forms.chapter.title = row?.title || ''
  forms.chapter.sortNo = row?.sortNo ?? 1
  forms.chapter.description = row?.description || ''
  dialogs.chapter = true
}

function openOffering(row) {
  editing.offering = row || null
  forms.offering.courseId = row?.courseId ?? null
  forms.offering.semester = row?.semester || ''
  forms.offering.className = row?.className || ''
  forms.offering.teacherId = row?.teacherId ?? null
  forms.offering.status = row?.status || 'OPEN'
  dialogs.offering = true
}

function openCompetition(row) {
  editing.competition = row || null
  forms.competition.name = row?.name || ''
  forms.competition.level = row?.level || ''
  forms.competition.courseDirectionId = row?.courseDirectionId ?? null
  forms.competition.description = row?.description || ''
  dialogs.competition = true
}

function requireText(value, message) {
  if (!value || !String(value).trim()) {
    ElMessage.warning(message)
    return false
  }
  return true
}

async function saveSpecialty() {
  if (!requireText(forms.specialty.name, '请填写专业名称')) return
  saving.value = true
  try {
    if (editing.specialty) {
      await http.put(`/catalog/specialties/${editing.specialty.id}`, { ...forms.specialty })
    } else {
      await http.post('/catalog/specialties', { ...forms.specialty })
    }
    ElMessage.success('保存成功')
    dialogs.specialty = false
    loadSpecialties()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function saveCourse() {
  if (!forms.course.specialtyId) {
    ElMessage.warning('请选择所属专业')
    return
  }
  if (!requireText(forms.course.name, '请填写课程名称')) return
  saving.value = true
  try {
    if (editing.course) {
      await http.put(`/catalog/courses/${editing.course.id}`, { ...forms.course })
    } else {
      await http.post('/catalog/courses', { ...forms.course })
    }
    ElMessage.success('保存成功')
    dialogs.course = false
    loadCourses()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function saveChapter() {
  if (!forms.chapter.courseId) {
    ElMessage.warning('请选择所属课程')
    return
  }
  if (!requireText(forms.chapter.title, '请填写章节标题')) return
  saving.value = true
  try {
    if (editing.chapter) {
      await http.put(`/catalog/chapters/${editing.chapter.id}`, { ...forms.chapter })
    } else {
      await http.post('/catalog/chapters', { ...forms.chapter })
    }
    ElMessage.success('保存成功')
    dialogs.chapter = false
    chapterCourseId.value = forms.chapter.courseId
    loadChapters()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function saveOffering() {
  if (!forms.offering.courseId) {
    ElMessage.warning('请选择课程')
    return
  }
  if (!requireText(forms.offering.semester, '请填写学期')) return
  saving.value = true
  try {
    if (editing.offering) {
      await http.put(`/catalog/offerings/${editing.offering.id}`, { ...forms.offering })
    } else {
      await http.post('/catalog/offerings', { ...forms.offering })
    }
    ElMessage.success('保存成功')
    dialogs.offering = false
    loadOfferings()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function saveCompetition() {
  if (!requireText(forms.competition.name, '请填写竞赛名称')) return
  saving.value = true
  try {
    if (editing.competition) {
      await http.put(`/catalog/competitions/${editing.competition.id}`, { ...forms.competition })
    } else {
      await http.post('/catalog/competitions', { ...forms.competition })
    }
    ElMessage.success('保存成功')
    dialogs.competition = false
    loadCompetitions()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

const deleteConfig = {
  specialty: { url: '/catalog/specialties', label: '专业方向', reload: () => loadSpecialties(), name: (row) => row.name },
  course: { url: '/catalog/courses', label: '课程', reload: () => loadCourses(), name: (row) => row.name },
  chapter: { url: '/catalog/chapters', label: '章节', reload: () => loadChapters(), name: (row) => row.title },
  offering: { url: '/catalog/offerings', label: '开课记录', reload: () => loadOfferings(), name: (row) => `${row.semester} ${row.className || ''}` },
  competition: { url: '/catalog/competitions', label: '竞赛分类', reload: () => loadCompetitions(), name: (row) => row.name }
}

async function removeItem(type, row) {
  const config = deleteConfig[type]
  try {
    await ElMessageBox.confirm(`确定删除${config.label}「${config.name(row)}」吗？`, '删除确认', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await http.delete(`${config.url}/${row.id}`)
    ElMessage.success('已删除')
    config.reload()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  loadSpecialties()
  loadCourses()
  loadCompetitions()
  if (isAdmin.value) {
    loadOfferings()
    loadTeachers()
  }
})
</script>
