import axios from 'axios'
import { ElMessage } from 'element-plus'

// 统一 API 封装：自动解包 Result，错误时弹出提示（含 traceId，便于日志检索）
const http = axios.create({ baseURL: '/api', timeout: 10000 })

http.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code === 0) return res.data
    // 错误提示带 traceId，模拟生产排障路径
    ElMessage.error(`${res.message}${res.traceId ? ' [traceId:' + res.traceId + ']' : ''}`)
    return Promise.reject(new Error(res.message))
  },
  (error) => {
    ElMessage.error('网络异常，请稍后重试')
    return Promise.reject(error)
  }
)

export default {
  // 商品
  categories: () => http.get('/product/category/list'),
  products: (params) => http.get('/product/list', { params }),
  product: (id) => http.get(`/product/${id}`),
  // 购物车
  cartList: () => http.get('/cart/list'),
  cartAdd: (productId, quantity) => http.post('/cart/add', { productId, quantity }),
  cartUpdate: (id, body) => http.put(`/cart/${id}`, body),
  cartRemove: (id) => http.delete(`/cart/${id}`),
  // 优惠券
  couponList: () => http.get('/coupon/list'),
  myCoupons: (status) => http.get('/coupon/my', { params: { status } }),
  couponReceive: (id) => http.post(`/coupon/receive/${id}`),
  // 订单
  orderToken: () => http.get('/order/token'),
  orderCreate: (data) => http.post('/order/create', data),
  orderPage: (params) => http.get('/order/page', { params }),
  orderDetail: (orderNo) => http.get(`/order/${orderNo}`),
  orderCancel: (orderNo) => http.post(`/order/cancel/${orderNo}`),
  // 支付
  paymentPay: (orderNo) => http.post('/payment/pay', { orderNo }),
  mockPay: (payNo) => http.post(`/payment/mock/pay/${payNo}`),
  paymentGet: (payNo) => http.get(`/payment/${payNo}`),
  // 秒杀
  seckillList: () => http.get('/seckill/activity/list'),
  seckillDetail: (id) => http.get(`/seckill/activity/${id}`),
  seckillBuy: (activityId) => http.post('/seckill/buy', { activityId }),
  // 售后
  refundApply: (orderNo, reason) => http.post('/refund/apply', { orderNo, reason }),
  refundPage: (params) => http.get('/refund/page', { params }),
  // 运营后台
  adminOverview: () => http.get('/admin/overview'),
  adminCreateSeckill: (data) => http.post('/admin/seckill/activity', data),
  adminReconRun: (bizDate) => http.post('/admin/recon/run', null, { params: { bizDate } }),
  adminReconTasks: (params) => http.get('/admin/recon/tasks', { params }),
  adminReconDiffs: (params) => http.get('/admin/recon/diffs', { params }),
  adminHandleDiff: (id, remark) => http.post(`/admin/recon/diff/${id}/handle`, { remark }),
  adminDeadMessages: () => http.get('/admin/outbox/dead'),
  adminRequeue: (id) => http.post(`/admin/outbox/${id}/requeue`),
  adminChaosCoupon: (fail) => http.post('/admin/chaos/coupon', { fail }),
  adminChaosPayment: (data) => http.post('/admin/chaos/payment', data),
  adminChaosReset: () => http.post('/admin/chaos/reset'),
  adminChaosStatus: () => http.get('/admin/chaos/status')
}
