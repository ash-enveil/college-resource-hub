import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/Login.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    redirect: '/resources',
    children: [
      {
        path: 'resources',
        name: 'resources',
        component: () => import('../views/ResourceList.vue'),
        meta: { title: '资源检索' }
      },
      {
        path: 'resources/:id',
        name: 'resource-detail',
        component: () => import('../views/ResourceDetail.vue'),
        meta: { title: '资源详情' }
      },
      {
        path: 'competitions',
        name: 'competitions',
        component: () => import('../views/CompetitionZone.vue'),
        meta: { title: '竞赛专区' }
      },
      {
        path: 'course-map',
        name: 'course-map',
        component: () => import('../views/CourseMap.vue'),
        meta: { title: '章节地图' }
      },
      {
        path: 'links',
        name: 'links',
        component: () => import('../views/Links.vue'),
        meta: { title: '学习链接' }
      },
      {
        path: 'favorites',
        name: 'favorites',
        component: () => import('../views/Favorites.vue'),
        meta: { title: '个人中心' }
      },
      {
        path: 'upload',
        name: 'upload',
        component: () => import('../views/Upload.vue'),
        meta: { title: '资源上传', roles: ['TEACHER', 'ADMIN'] }
      },
      {
        path: 'audit',
        name: 'audit',
        component: () => import('../views/Audit.vue'),
        meta: { title: '资源审核', roles: ['ADMIN'] }
      },
      {
        path: 'stats',
        name: 'stats',
        component: () => import('../views/Stats.vue'),
        meta: { title: '统计分析', roles: ['ADMIN'] }
      },
      {
        path: 'catalog',
        name: 'catalog',
        component: () => import('../views/Catalog.vue'),
        meta: { title: '课程目录', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'users',
        name: 'users',
        component: () => import('../views/Users.vue'),
        meta: { title: '用户管理', roles: ['ADMIN'] }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFound.vue'),
    meta: { public: true, title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · 学院课程与竞赛资源管理平台` : '学院课程与竞赛资源管理平台'
  const token = localStorage.getItem('token')
  if (to.meta.public) {
    // 已登录时访问登录页，直接回到资源检索
    if (token && to.path === '/login') return '/resources'
    return true
  }
  if (!token) return '/login'
  let user = null
  try {
    user = JSON.parse(localStorage.getItem('user') || 'null')
  } catch (e) {
    user = null
  }
  if (to.meta.roles && (!user || !to.meta.roles.includes(user.role))) {
    return '/resources'
  }
  return true
})

export default router
