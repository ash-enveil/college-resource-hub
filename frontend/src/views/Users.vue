<template>
  <div class="page">
    <el-card>
      <template #header>
        <div class="card-head">
          <span>用户管理</span>
          <el-button type="primary" @click="openCreate">新增用户</el-button>
        </div>
      </template>

      <el-form class="toolbar gap-bottom" inline @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="用户名 / 姓名" clearable style="width: 200px" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.role" clearable placeholder="全部" style="width: 130px">
            <el-option v-for="item in ROLES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" stripe border>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" width="150" />
        <el-table-column prop="realName" label="姓名" width="140" />
        <el-table-column label="角色" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="roleTag(row.role)" effect="plain">{{ roleLabel(row.role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="所属专业" width="160">
          <template #default="{ row }">{{ specialtyName(row.specialtyId) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="userStatusTag(row.status)" effect="plain">{{ userStatusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="openReset(row)">重置密码</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        :page-sizes="[10, 20, 50]"
        :page-size="query.size"
        :current-page="query.page"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </el-card>

    <el-dialog v-model="formVisible" :title="editingId ? '编辑用户' : '新增用户'" width="520px">
      <el-form label-width="90px">
        <el-form-item label="用户名" required>
          <el-input v-model="form.username" :disabled="!!editingId" maxlength="32" placeholder="3-32 位字母、数字或下划线" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password placeholder="6-64 位" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="form.realName" maxlength="64" />
        </el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="form.role" style="width: 100%">
            <el-option v-for="item in ROLES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属专业">
          <el-select v-model="form.specialtyId" clearable filterable placeholder="可选" style="width: 100%">
            <el-option v-for="s in specialties" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option v-for="item in USER_STATUS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resetVisible" title="重置密码" width="420px">
      <el-form label-width="80px">
        <el-form-item label="用户">
          <span>{{ resetTarget?.realName }}（{{ resetTarget?.username }}）</span>
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="resetPassword" type="password" show-password placeholder="6-64 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="doReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'
import { ROLES, USER_STATUS, roleLabel, roleTag, userStatusLabel, userStatusTag } from '../utils/dict'
import { formatDate } from '../utils/format'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const specialties = ref([])

const query = reactive({ keyword: '', role: '', page: 1, size: 10 })

const formVisible = ref(false)
const editingId = ref(null)
const form = reactive({ username: '', password: '', realName: '', role: 'STUDENT', specialtyId: null, status: 'ACTIVE' })

const resetVisible = ref(false)
const resetTarget = ref(null)
const resetPassword = ref('')

// 专业列表在表格中按行查询，预先建索引避免每行线性查找
const specialtyNameMap = computed(() => new Map(specialties.value.map((item) => [item.id, item.name])))

function specialtyName(id) {
  const name = specialtyNameMap.value.get(id)
  return name === undefined ? '—' : name
}

async function load() {
  loading.value = true
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.role) params.role = query.role
    const data = await http.get('/admin/users', { params })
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

function search() {
  query.page = 1
  load()
}

function reset() {
  query.keyword = ''
  query.role = ''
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

function openCreate() {
  editingId.value = null
  Object.assign(form, { username: '', password: '', realName: '', role: 'STUDENT', specialtyId: null, status: 'ACTIVE' })
  formVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    username: row.username,
    password: '',
    realName: row.realName,
    role: row.role,
    specialtyId: row.specialtyId ?? null,
    status: row.status || 'ACTIVE'
  })
  formVisible.value = true
}

async function save() {
  if (!editingId.value) {
    if (!/^[a-zA-Z0-9_]{3,32}$/.test(form.username)) {
      ElMessage.warning('用户名需为 3-32 位字母、数字或下划线')
      return
    }
    if (!form.password || form.password.length < 6) {
      ElMessage.warning('初始密码长度需为 6-64 位')
      return
    }
  }
  if (!form.realName.trim()) {
    ElMessage.warning('请填写姓名')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await http.put(`/admin/users/${editingId.value}`, {
        realName: form.realName.trim(),
        role: form.role,
        specialtyId: form.specialtyId,
        status: form.status
      })
    } else {
      await http.post('/admin/users', {
        username: form.username.trim(),
        password: form.password,
        realName: form.realName.trim(),
        role: form.role,
        specialtyId: form.specialtyId,
        status: form.status
      })
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

function openReset(row) {
  resetTarget.value = row
  resetPassword.value = ''
  resetVisible.value = true
}

async function doReset() {
  if (!resetPassword.value || resetPassword.value.length < 6) {
    ElMessage.warning('新密码长度需为 6-64 位')
    return
  }
  saving.value = true
  try {
    await http.post(`/admin/users/${resetTarget.value.id}/reset-password`, { newPassword: resetPassword.value })
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.realName}（${row.username}）」吗？`, '删除用户', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await http.delete(`/admin/users/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(() => {
  load()
  http.get('/catalog/specialties').then((data) => { specialties.value = data || [] }).catch(() => {})
})
</script>
