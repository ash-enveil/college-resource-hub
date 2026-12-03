<template>
  <div class="login-page">
    <div class="login-card">
      <div class="intro">
        <h1>学院课程与竞赛<br />资源管理平台</h1>
        <p>课程资料统一归档，竞赛备赛资料按分类聚合，支持协同过滤推荐与查重审核。</p>
        <ul>
          <li>资源检索 · 个性化推荐</li>
          <li>竞赛专区 · 备赛资料聚合</li>
          <li>审核查重 · 统计分析</li>
        </ul>
      </div>
      <div class="form-panel">
        <h2>登录</h2>
        <p class="welcome">欢迎回来，请使用学院账号登录</p>
        <el-form :model="form" label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名">
            <el-input v-model="form.username" placeholder="请输入用户名" size="large" clearable />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              show-password
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" size="large" native-type="submit" :loading="loading" class="submit">
            登 录
          </el-button>
        </el-form>
        <div class="demo">
          <div class="demo-title">演示账号（密码 123456）</div>
          <div class="demo-list">
            <el-tag
              v-for="account in demoAccounts"
              :key="account.username"
              class="demo-tag"
              effect="plain"
              :type="account.tag"
              @click="fill(account.username)"
            >
              {{ account.username }} · {{ account.label }}
            </el-tag>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'
import { saveUser } from '../utils/format'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'student', password: '123456' })

const demoAccounts = [
  { username: 'admin', label: '管理员', tag: 'danger' },
  { username: 'teacher', label: '教师', tag: 'warning' },
  { username: 'student', label: '学生', tag: 'info' }
]

function fill(username) {
  form.username = username
  form.password = '123456'
}

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const data = await http.post('/auth/login', { username: form.username, password: form.password })
    localStorage.setItem('token', data.token)
    saveUser({
      id: data.id,
      username: data.username,
      realName: data.realName,
      role: data.role,
      specialtyId: data.specialtyId
    })
    ElMessage.success('登录成功')
    router.push('/resources')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f2d3d 0%, #2f4a6d 55%, #3f7bbf 100%);
  padding: 24px;
}

.login-card {
  width: 860px;
  max-width: 100%;
  min-height: 460px;
  background: #fff;
  border-radius: 12px;
  display: flex;
  overflow: hidden;
  box-shadow: 0 18px 48px rgba(15, 30, 50, 0.28);
}

.intro {
  flex: 1;
  padding: 46px 40px;
  color: #fff;
  background: linear-gradient(160deg, #22344a, #2d4a6b);
}

.intro h1 {
  font-size: 26px;
  line-height: 1.45;
  margin: 0 0 16px;
  font-weight: 700;
}

.intro p {
  color: #c6d3e2;
  line-height: 1.8;
  font-size: 13px;
  margin: 0 0 26px;
}

.intro ul {
  margin: 0;
  padding-left: 18px;
  color: #a9bcd2;
  font-size: 13px;
  line-height: 2.1;
}

.form-panel {
  width: 380px;
  padding: 44px 40px;
}

.form-panel h2 {
  margin: 0;
  font-size: 22px;
}

.welcome {
  color: #909399;
  font-size: 13px;
  margin: 6px 0 24px;
}

.submit {
  width: 100%;
  margin-top: 4px;
}

.demo {
  margin-top: 26px;
  border-top: 1px dashed #ebeef5;
  padding-top: 16px;
}

.demo-title {
  font-size: 12px;
  color: #909399;
  margin-bottom: 10px;
}

.demo-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.demo-tag {
  cursor: pointer;
}

@media (max-width: 760px) {
  .intro {
    display: none;
  }

  .form-panel {
    width: 100%;
  }
}
</style>
