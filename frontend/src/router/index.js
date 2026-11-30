import { createRouter, createWebHistory } from 'vue-router'
import { session, refreshSession } from '@/services/session'
import { workspace, loadWorkspace } from '@/services/workspace'
import HomeView from '@/views/HomeView.vue'
import LoginView from '@/views/LoginView.vue'
import AdminLayout from '@/layouts/AdminLayout.vue'
import OverviewView from '@/views/OverviewView.vue'
import PosView from '@/views/PosView.vue'
import ReportsView from '@/views/ReportsView.vue'
import RecordsView from '@/views/RecordsView.vue'
import LiveOrdersView from '@/vue/views/LiveOrdersView.vue'
import LiveShiftsView from '@/vue/views/LiveShiftsView.vue'
import LiveStaffView from '@/vue/views/LiveStaffView.vue'
import LiveAuditView from '@/vue/views/LiveAuditView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
      meta: { publicShell: true },
    },
    {
      path: '/login',
      name: 'login',
      component: LoginView,
    },
    {
      path: '/app',
      component: AdminLayout,
      redirect: '/app/overview',
      meta: { requiresAuth: true },
      children: [
        {
          path: 'overview',
          name: 'app-overview',
          component: OverviewView,
          meta: { group: 'Vận hành', title: 'Tổng quan quán' },
        },
        {
          path: 'pos',
          name: 'app-pos',
          component: PosView,
          meta: { group: 'Vận hành', title: 'Bán hàng tại quầy (POS)' },
        },
        {
          path: 'reports',
          name: 'app-reports',
          component: ReportsView,
          meta: { group: 'Vận hành', title: 'Báo cáo doanh thu' },
        },
        {
          path: 'orders',
          name: 'app-orders',
          component: LiveOrdersView,
          meta: { group: 'Vận hành', title: 'Đơn hàng & Hóa đơn' },
        },
        {
          path: 'shifts',
          name: 'app-shifts',
          component: LiveShiftsView,
          meta: { group: 'Quản trị', title: 'Ca làm & Kiểm đếm' },
        },
        {
          path: 'staff',
          name: 'app-staff',
          component: LiveStaffView,
          meta: { group: 'Quản trị', title: 'Nhân sự & Phân quyền' },
        },
        {
          path: 'audit',
          name: 'app-audit',
          component: LiveAuditView,
          meta: { group: 'Quản trị', title: 'Nhật ký hệ thống' },
        },
        {
          path: 'data',
          name: 'app-data',
          component: RecordsView,
          meta: { group: 'Quản trị', title: 'Dữ liệu hệ thống' },
        },
      ],
    },
  ],
  scrollBehavior(to) {
    if (to.hash) {
      return {
        el: to.hash,
        behavior: 'smooth',
        top: 70,
      }
    }
    return { top: 0 }
  },
})

router.beforeEach(async (to) => {
  if (!to.matched.some((r) => r.meta?.requiresAuth)) {
    return true
  }
  const user = session.user || (await refreshSession())
  if (!user) {
    return { path: '/login', query: { next: to.fullPath } }
  }
  if (!workspace.loaded) {
    await loadWorkspace().catch(() => {})
  }
  return true
})

export default router
