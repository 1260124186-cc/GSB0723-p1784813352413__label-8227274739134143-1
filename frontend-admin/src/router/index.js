/**
 * 路由配置
 * 定义所有页面路由和导航守卫
 */
import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/store/user'

// 路由配置
const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', requiresAuth: false }
  },
  {
    path: '/',
    component: () => import('@/views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '数据概览', icon: 'DataAnalysis' }
      },
      {
        path: 'statistics',
        name: 'Statistics',
        component: () => import('@/views/Statistics.vue'),
        meta: { title: '数据统计大屏', icon: 'TrendCharts' }
      },
      {
        path: 'hazard',
        name: 'HazardList',
        component: () => import('@/views/hazard/HazardList.vue'),
        meta: { title: '隐患管理', icon: 'Warning' }
      },
      {
        path: 'hazard/:id',
        name: 'HazardDetail',
        component: () => import('@/views/hazard/HazardDetail.vue'),
        meta: { title: '隐患详情', hidden: true }
      },
      {
        path: 'shutdown-window',
        name: 'ShutdownWindowList',
        component: () => import('@/views/shutdownWindow/ShutdownWindowList.vue'),
        meta: { title: '停工窗口', icon: 'Refrigerator' }
      },
      {
        path: 'user',
        name: 'UserList',
        component: () => import('@/views/user/UserList.vue'),
        meta: { title: '用户管理', icon: 'User' }
      },
      {
        path: 'regulation',
        name: 'RegulationList',
        component: () => import('@/views/regulation/RegulationList.vue'),
        meta: { title: '法规管理', icon: 'Document' }
      },
      {
        path: 'log',
        name: 'LogList',
        component: () => import('@/views/log/LogList.vue'),
        meta: { title: '操作日志', icon: 'List' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

// 创建路由实例
const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫 - 验证登录状态
router.beforeEach((to, from, next) => {
  // 设置页面标题
  document.title = `${to.meta.title || '隐患排查系统'} - 管理后台`

  const userStore = useUserStore()
  const requiresAuth = to.meta.requiresAuth !== false

  if (requiresAuth && !userStore.token) {
    // 需要登录但未登录,跳转到登录页
    next({ name: 'Login', query: { redirect: to.fullPath } })
  } else if (to.name === 'Login' && userStore.token) {
    // 已登录访问登录页,跳转到首页
    next({ name: 'Dashboard' })
  } else {
    next()
  }
})

export default router
