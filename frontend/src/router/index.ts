import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    systemAdmin?: boolean
    businessAdmin?: boolean
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/change-password',
    name: 'change-password',
    component: () => import('@/views/ChangePasswordView.vue')
  },
  {
    path: '/',
    component: () => import('@/layouts/AppShell.vue'),
    children: [
      {
        path: '',
        redirect: '/dashboard'
      },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue')
      },
      {
        path: 'business/projects',
        name: 'projects',
        component: () => import('@/views/projects/ProjectsView.vue')
      },
      {
        path: 'business/projects/:id',
        name: 'project-detail',
        component: () => import('@/views/projects/ProjectDetailView.vue')
      },
      {
        path: 'business/contracts',
        name: 'contracts',
        component: () => import('@/views/contracts/ContractsView.vue')
      },
      {
        path: 'business/contracts/:id',
        name: 'contract-detail',
        component: () => import('@/views/contracts/ContractDetailView.vue')
      },
      {
        path: 'business/revenue',
        name: 'revenue',
        component: () => import('@/views/invoices/InvoicesView.vue')
      },
      {
        path: 'business/revenue/invoices/new',
        name: 'invoice-new',
        component: () => import('@/views/invoices/InvoiceEditorView.vue')
      },
      {
        path: 'business/revenue/invoices/:id/edit',
        name: 'invoice-edit',
        component: () => import('@/views/invoices/InvoiceEditorView.vue')
      },
      {
        path: 'business/revenue/invoices/:id',
        name: 'invoice-detail',
        component: () => import('@/views/invoices/InvoiceDetailView.vue')
      },
      {
        path: 'business/costs',
        component: () => import('@/views/PlaceholderView.vue'),
        props: { title: '成本费用', description: '项目成本、付款和部门费用将在阶段三实现。' }
      },
      {
        path: 'business/accounting',
        component: () => import('@/views/PlaceholderView.vue'),
        props: { title: '月度核算', description: '目标、审核、结账和快照将在阶段四实现。' }
      },
      {
        path: 'business/analysis',
        component: () => import('@/views/PlaceholderView.vue'),
        props: { title: '经营分析', description: '项目和合同分析将在阶段四实现。' }
      },
      {
        path: 'admin/departments',
        name: 'departments',
        component: () => import('@/views/admin/DepartmentsView.vue'),
        meta: { businessAdmin: true }
      },
      {
        path: 'admin/users',
        name: 'users',
        component: () => import('@/views/admin/UsersView.vue'),
        meta: { systemAdmin: true }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  await auth.initialize()

  if (to.meta.public) {
    return auth.isAuthenticated ? { name: 'dashboard' } : true
  }
  if (!auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (auth.user?.mustChangePassword && to.name !== 'change-password') {
    return { name: 'change-password' }
  }
  if (!auth.user?.mustChangePassword && to.name === 'change-password') {
    return { name: 'dashboard' }
  }
  if (to.meta.systemAdmin && !auth.isSystemAdmin) {
    return { name: 'dashboard' }
  }
  if (to.meta.businessAdmin && !auth.isSystemAdmin && !auth.isBusinessAdmin) {
    return { name: 'dashboard' }
  }
  return true
})

export default router
