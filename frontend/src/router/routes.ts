import type { RouteRecordRaw } from 'vue-router'

export const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    component: () => import('@/layouts/AuthLayout.vue'),
    children: [
      {
        path: '',
        name: 'Login',
        component: () => import('@/views/login/index.vue'),
        meta: { title: '登录', public: true }
      }
    ]
  },
  {
    path: '/',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/home',
    children: [
      {
        path: 'home',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'select',
        name: 'Select',
        component: () => import('@/views/select/index.vue'),
        meta: { title: '智能选型', permission: 'ai:chat' }
      },
      {
        path: 'quotations',
        name: 'QuotationList',
        component: () => import('@/views/quotation/list/index.vue'),
        meta: { title: '报价列表', permission: 'quotation:view' }
      },
      {
        path: 'quotations/compare',
        name: 'QuotationCompare',
        component: () => import('@/views/quotation/compare/index.vue'),
        meta: { title: '方案对比', permission: 'quotation:view' }
      },
      {
        path: 'quotations/new',
        name: 'QuotationCreate',
        component: () => import('@/views/quotation/edit/index.vue'),
        meta: { title: '新建报价', permission: 'quotation:create' }
      },
      {
        path: 'quotations/:id',
        name: 'QuotationEdit',
        component: () => import('@/views/quotation/edit/index.vue'),
        meta: { title: '报价编辑', permission: 'quotation:view' }
      },
      {
        path: 'approvals',
        name: 'Approval',
        component: () => import('@/views/approval/index.vue'),
        meta: { title: '审批中心', permission: 'approval:view' }
      },
      {
        path: 'customers',
        name: 'Customer',
        component: () => import('@/views/customer/index.vue'),
        meta: { title: '客户与商机', permission: 'customer:view' }
      },
      {
        path: 'orders',
        name: 'Order',
        component: () => import('@/views/order/index.vue'),
        meta: { title: '订单', permission: 'order:view' }
      },
      {
        path: 'admin/products',
        name: 'AdminProducts',
        component: () => import('@/views/admin/products/index.vue'),
        meta: { title: '商品管理', permission: 'product:view' }
      },
      {
        path: 'admin/kb',
        name: 'AdminKb',
        component: () => import('@/views/admin/kb/index.vue'),
        meta: { title: '知识库与评测', permission: 'ai:kb' }
      },
      {
        path: 'admin/users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/users/index.vue'),
        meta: { title: '用户与权限', permission: 'system:user' }
      }
    ]
  },
  {
    path: '/screen',
    component: () => import('@/layouts/BlankLayout.vue'),
    children: [
      {
        path: '',
        name: 'Screen',
        component: () => import('@/views/screen/index.vue'),
        meta: { title: '经营大屏', permission: 'dashboard:view' }
      }
    ]
  },
  {
    path: '/share/:token',
    component: () => import('@/layouts/BlankLayout.vue'),
    children: [
      {
        path: '',
        name: 'Share',
        component: () => import('@/views/share/index.vue'),
        meta: { title: '报价分享', public: true }
      }
    ]
  },
  {
    path: '/403',
    component: () => import('@/layouts/BlankLayout.vue'),
    children: [
      {
        path: '',
        name: 'Forbidden',
        component: () => import('@/views/error/403.vue'),
        meta: { title: '无权限', public: true }
      }
    ]
  },
  {
    path: '/500',
    component: () => import('@/layouts/BlankLayout.vue'),
    children: [
      {
        path: '',
        name: 'ServerError',
        component: () => import('@/views/error/500.vue'),
        meta: { title: '服务异常', public: true }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    component: () => import('@/layouts/BlankLayout.vue'),
    children: [
      {
        path: '',
        name: 'NotFound',
        component: () => import('@/views/error/404.vue'),
        meta: { title: '页面不存在', public: true }
      }
    ]
  }
]
