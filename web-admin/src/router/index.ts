import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/Login.vue'),
      meta: { public: true }
    },
    {
      path: '/',
      component: () => import('@/layouts/AdminLayout.vue'),
      children: [
        { path: '', redirect: '/dashboard' },
        { path: 'dashboard', name: 'dashboard', component: () => import('@/views/Dashboard.vue') },
        {
          path: 'leads',
          name: 'leads',
          component: () => import('@/views/Leads.vue'),
          meta: { title: '公海线索' }
        },
        {
          path: 'customers',
          name: 'customers',
          component: () => import('@/views/Customers.vue'),
          meta: { title: '全局客户' }
        },
        {
          path: 'products',
          name: 'products',
          component: () => import('@/views/Products.vue'),
          meta: { title: '商品管理' }
        },
        { path: 'accounts', name: 'accounts', component: () => import('@/views/Accounts.vue') },
        { path: 'logs', name: 'logs', component: () => import('@/views/Logs.vue') },
        {
          path: 'settings',
          name: 'settings',
          component: () => import('@/views/Settings.vue'),
          meta: { title: '系统设置' }
        }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
  ]
})

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  const auth = useAuthStore()
  if (!auth.ready) {
    await auth.bootstrap()
  }
  if (!auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
