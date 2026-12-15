import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/', name: 'home', component: () => import('../views/HomeView.vue') },
  { path: '/product/:id', name: 'product', component: () => import('../views/ProductDetailView.vue') },
  { path: '/cart', name: 'cart', component: () => import('../views/CartView.vue') },
  { path: '/coupon', name: 'coupon', component: () => import('../views/CouponCenterView.vue') },
  { path: '/checkout', name: 'checkout', component: () => import('../views/CheckoutView.vue') },
  { path: '/pay/:payNo', name: 'pay', component: () => import('../views/PayView.vue') },
  { path: '/orders', name: 'orders', component: () => import('../views/OrderListView.vue') },
  { path: '/order/:orderNo', name: 'orderDetail', component: () => import('../views/OrderDetailView.vue') },
  { path: '/seckill', name: 'seckill', component: () => import('../views/SeckillView.vue') },
  { path: '/refund', name: 'refund', component: () => import('../views/RefundView.vue') },
  { path: '/admin', name: 'admin', component: () => import('../views/AdminView.vue') }
]

export default createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})
