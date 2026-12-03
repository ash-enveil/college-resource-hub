<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="brand">
        <div class="brand-title">学院资源平台</div>
        <div class="brand-sub">课程 · 竞赛 · 备赛</div>
      </div>
      <el-menu :default-active="activeMenu" router class="menu" :collapse="false">
        <el-menu-item-group title="资源服务">
          <el-menu-item index="/resources">资源检索</el-menu-item>
          <el-menu-item index="/competitions">竞赛专区</el-menu-item>
          <el-menu-item index="/course-map">章节地图</el-menu-item>
          <el-menu-item index="/links">学习链接</el-menu-item>
          <el-menu-item index="/favorites">个人中心</el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group v-if="isTeacherOrAdmin" title="资源建设">
          <el-menu-item index="/upload">资源上传</el-menu-item>
          <el-menu-item index="/favorites?tab=uploads">我的资源</el-menu-item>
          <el-menu-item v-if="!isAdmin" index="/catalog?tab=competitions">竞赛分类</el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group v-if="isAdmin" title="平台管理">
          <el-menu-item index="/audit">资源审核</el-menu-item>
          <el-menu-item index="/stats">统计分析</el-menu-item>
          <el-menu-item index="/catalog">课程目录</el-menu-item>
          <el-menu-item index="/users">用户管理</el-menu-item>
        </el-menu-item-group>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-title">{{ pageTitle }}</div>
        <el-dropdown trigger="click" @command="onCommand">
          <span class="user-trigger">
            <span class="user-name">{{ user.realName || user.username }}</span>
            <el-tag size="small" :type="roleTag(user.role)" effect="light">{{ roleLabel(user.role) }}</el-tag>
            <span class="caret">▾</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">个人中心</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <component :is="Component" />
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { readUser } from '../utils/format'
import { roleLabel, roleTag } from '../utils/dict'

const route = useRoute()
const router = useRouter()

const user = ref(readUser() || {})
watch(() => route.path, () => {
  user.value = readUser() || {}
})
const isAdmin = computed(() => user.value.role === 'ADMIN')
const isTeacherOrAdmin = computed(() => ['TEACHER', 'ADMIN'].includes(user.value.role))

const pageTitle = computed(() => route.meta.title || '学院课程与竞赛资源管理平台')
const activeMenu = computed(() => {
  const path = route.path
  if (path.startsWith('/resources')) return '/resources'
  return path
})

function onCommand(command) {
  if (command === 'profile') {
    router.push('/favorites')
    return
  }
  if (command === 'logout') {
    ElMessageBox.confirm('确定退出登录吗？', '退出登录', { type: 'warning' })
      .then(() => {
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        ElMessage.success('已退出登录')
        router.push('/login')
      })
      .catch(() => {})
  }
}
</script>

<style scoped>
.layout {
  min-height: 100vh;
}

.aside {
  background: #1f2d3d;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.brand {
  padding: 18px 20px 14px;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand-title {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 1px;
}

.brand-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #8fa3b8;
}

.menu {
  flex: 1;
  border-right: none;
  --el-menu-bg-color: #1f2d3d;
  --el-menu-text-color: #c0c8d4;
  --el-menu-hover-bg-color: #263445;
  --el-menu-active-color: #ffffff;
}

.menu :deep(.el-menu-item-group__title) {
  padding-left: 20px !important;
  color: #7c8ea3;
  font-size: 12px;
}

.menu :deep(.el-menu-item) {
  height: 44px;
  line-height: 44px;
  margin: 2px 10px;
  border-radius: 6px;
}

.menu :deep(.el-menu-item.is-active) {
  background: #409eff;
  color: #fff;
}

.header {
  height: 60px;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
}

.user-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
  color: #303133;
}

.user-name {
  font-size: 14px;
}

.caret {
  font-size: 12px;
  color: #909399;
}

.main {
  padding: 16px;
  background: #f0f2f5;
}

@media (max-width: 1100px) {
  .aside {
    width: 180px !important;
  }
}
</style>
