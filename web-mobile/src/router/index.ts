import { createRouter, createWebHistory } from 'vue-router'
import { ACCESS_TOKEN_KEY } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { isWeCom, weComAuthorizeUrl } from '@/utils/wecom'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/Login.vue'),
      meta: { public: true }
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/Register.vue'),
      meta: { public: true }
    },
    {
      path: '/',
      component: () => import('@/layouts/MainLayout.vue'),
      children: [
        { path: '', redirect: '/workbench' },
        { path: 'workbench', name: 'workbench', component: () => import('@/views/Workbench.vue') },
        { path: 'customers', name: 'customers', component: () => import('@/views/Customers.vue') },
        { path: 'todos', name: 'todos', component: () => import('@/views/Todos.vue') },
        { path: 'map', name: 'map', component: () => import('@/views/Map.vue') },
        { path: 'map/pick', name: 'map-pick', component: () => import('@/views/Map.vue') },
        { path: 'profile', name: 'profile', component: () => import('@/views/Profile.vue') }
      ]
    },
    {
      path: '/customers/:id',
      name: 'customer-detail',
      component: () => import('@/views/CustomerDetail.vue')
    },
    {
      path: '/leads',
      name: 'leads',
      component: () => import('@/views/Leads.vue')
    },
    {
      path: '/products',
      name: 'products',
      component: () => import('@/views/Products.vue')
    },
    {
      path: '/quotes',
      name: 'quotes',
      component: () => import('@/views/Quotes.vue')
    },
    {
      path: '/quotes/new',
      name: 'quote-new',
      component: () => import('@/views/QuoteForm.vue')
    },
    {
      path: '/quotes/:id/edit',
      name: 'quote-edit',
      component: () => import('@/views/QuoteForm.vue')
    },
    {
      path: '/contracts',
      name: 'contracts',
      component: () => import('@/views/Contracts.vue')
    },
    {
      path: '/contracts/new',
      name: 'contract-new',
      component: () => import('@/views/ContractCreate.vue')
    },
    {
      path: '/contracts/:id',
      name: 'contract-detail',
      component: () => import('@/views/ContractDetail.vue')
    },
    {
      path: '/sign',
      name: 'customer-sign',
      component: () => import('@/views/CustomerSign.vue'),
      meta: { public: true }
    },
    {
      path: '/placeholder/:title',
      name: 'placeholder',
      component: () => import('@/views/Placeholder.vue')
    },
    { path: '/:pathMatch(.*)*', redirect: '/workbench' }
  ]
})

router.beforeEach(async (to) => {
  if (to.query.sign && to.name !== 'customer-sign') {
    return { name: 'customer-sign', query: { sign: to.query.sign, code: to.query.code } }
  }
  if (to.meta.public) {
    if (
      (to.name === 'login' || to.name === 'register') &&
      localStorage.getItem(ACCESS_TOKEN_KEY)
    ) {
      return { name: 'workbench' }
    }
    return true
  }
  const auth = useAuthStore()
  if (!auth.ready) {
    await auth.bootstrap()
  }
  if (!auth.isLoggedIn) {
    if (isWeCom()) {
      window.location.assign(weComAuthorizeUrl(to.fullPath))
      return false
    }
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
