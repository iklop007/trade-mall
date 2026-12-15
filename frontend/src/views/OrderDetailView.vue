<template>
  <div class="page-container" v-if="vo">
    <el-breadcrumb separator="/" class="crumbs">
      <el-breadcrumb-item :to="{ path: '/orders' }">我的订单</el-breadcrumb-item>
      <el-breadcrumb-item>订单详情</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="detail-card">
      <!-- 状态头 -->
      <div class="status-head">
        <h2>{{ statusText(vo.order.status) }}</h2>
        <p class="status-hint">{{ statusHint(vo.order.status) }}</p>
      </div>

      <!-- 物流信息（履约单） -->
      <div v-if="vo.fulfillment" class="logistics">
        <div class="logi-title">物流信息</div>
        <div class="logi-body">
          <div>{{ vo.fulfillment.logisticsCompany }}　运单号：{{ vo.fulfillment.logisticsNo }}</div>
          <div class="logi-time">发货时间：{{ vo.fulfillment.shipTime }}
            <template v-if="vo.fulfillment.signTime">签收时间：{{ vo.fulfillment.signTime }}</template></div>
        </div>
      </div>

      <!-- 订单状态时间线（事件溯源流水） -->
      <div class="timeline-card">
        <div class="logi-title">订单状态流转（事件流水，可审计）</div>
        <el-timeline class="timeline">
          <el-timeline-item v-for="e in vo.events" :key="e.id"
                            :timestamp="e.createdAt" placement="top"
                            :type="timelineType(e)">
            <b>{{ statusText(e.toStatus) }}</b>
            <span class="event-remark">（{{ e.eventType }}）{{ e.remark }}</span>
            <span class="event-from" v-if="e.fromStatus > 0">← {{ statusText(e.fromStatus) }}</span>
          </el-timeline-item>
        </el-timeline>
      </div>

      <!-- 收货信息 -->
      <div class="section">
        <div class="logi-title">收货信息</div>
        <p>{{ vo.order.receiverName }}　{{ vo.order.receiverPhone }}</p>
        <p>{{ vo.order.receiverAddress }}</p>
        <p v-if="vo.order.remark" class="remark">备注：{{ vo.order.remark }}</p>
      </div>

      <!-- 商品明细 -->
      <div class="section">
        <div class="logi-title">商品明细</div>
        <div v-for="item in vo.items" :key="item.id" class="item-row">
          <img :src="item.productImage" />
          <div class="item-name">{{ item.productTitle }}</div>
          <span>¥{{ item.price }} × {{ item.quantity }}</span>
          <span class="price">¥{{ item.totalAmount }}</span>
        </div>
      </div>

      <!-- 金额与操作 -->
      <div class="amount-bar">
        <span>商品总额 ¥{{ vo.order.totalAmount }}
          优惠 -¥{{ vo.order.discountAmount }}
          <b>实付 <span class="price big">¥{{ vo.order.payAmount }}</span></b></span>
        <div class="actions">
          <el-button v-if="vo.order.status === 10" type="danger" round @click="goPay">去支付</el-button>
          <el-button v-if="vo.order.status === 10" round @click="cancel">取消订单</el-button>
          <el-button v-if="[20, 30, 40].includes(vo.order.status)" type="warning" round @click="applyRefund">申请退款</el-button>
        </div>
      </div>

      <!-- 售后单信息 -->
      <div v-if="vo.refund" class="section refund-card">
        <div class="logi-title">售后单（{{ vo.refund.refundNo }}）</div>
        <p>退款原因：{{ vo.refund.reason }}</p>
        <p>退款金额：¥{{ vo.refund.refundAmount }}
          状态：<el-tag size="small">{{ refundStatusText(vo.refund.status) }}</el-tag></p>
        <p v-if="vo.refund.auditRemark">审核备注：{{ vo.refund.auditRemark }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const route = useRoute()
const router = useRouter()
const vo = ref(null)

const STATUS_TEXT = {
  0: '订单创建', 10: '待支付', 20: '待发货', 30: '运输中', 40: '待确认',
  50: '交易成功', 60: '已关闭', 70: '退款中', 80: '已退款'
}

function statusText(s) { return STATUS_TEXT[s] || '未知' }

function statusHint(s) {
  return {
    10: '请在 30 分钟内完成支付，超时订单将自动关闭并回补库存',
    20: '仓库正在拣货打包，即将发货',
    30: '商品运输中，请耐心等待',
    40: '请确认收货，超时将自动确认',
    50: '交易已完成，感谢您的购买',
    60: '订单已关闭，预扣库存已回补',
    70: '退款审核中，请耐心等待',
    80: '退款已原路退回'
  }[s] || ''
}

const REFUND_TEXT = { 1: '申请中', 2: '已同意', 3: '已拒绝', 4: '退款成功', 5: '退款失败' }
function refundStatusText(s) { return REFUND_TEXT[s] || '未知' }

function timelineType(e) {
  if ([60, 80].includes(e.toStatus)) return 'danger'
  if (e.toStatus === 50) return 'success'
  return 'primary'
}

onMounted(async () => {
  vo.value = await api.orderDetail(route.params.orderNo)
})

function goPay() { router.push(`/pay/${vo.value.order.orderNo}`) }

async function cancel() {
  await ElMessageBox.confirm('确定取消该订单吗？', '取消订单', { type: 'warning' })
  await api.orderCancel(vo.value.order.orderNo)
  ElMessage.success('订单已取消')
  vo.value = await api.orderDetail(route.params.orderNo)
}

async function applyRefund() {
  const { value } = await ElMessageBox.prompt('请输入退款原因', '申请退款', {
    inputValue: '不想要了', confirmButtonText: '提交申请', cancelButtonText: '取消'
  })
  if (value) {
    await api.refundApply(vo.value.order.orderNo, value)
    ElMessage.success('退款申请已提交')
    vo.value = await api.orderDetail(route.params.orderNo)
  }
}
</script>

<style scoped>
.crumbs { margin-bottom: 14px; }

.detail-card {
  background: #fff;
  border-radius: 10px;
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.status-head h2 { color: var(--mall-orange); }

.status-hint { color: #999; font-size: 13px; margin-top: 6px; }

.logistics, .section {
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  padding: 16px;
  color: #555;
  font-size: 13px;
  line-height: 1.9;
}

.logi-title { font-weight: 700; color: #333; margin-bottom: 8px; }

.logi-time { color: #999; }

.timeline-card {
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  padding: 16px;
}

.timeline { padding-left: 4px; }

.event-remark { color: #777; font-size: 12px; }

.event-from { color: #bbb; font-size: 12px; }

.item-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 8px 0;
}

.item-row img { width: 52px; height: 52px; border-radius: 6px; }

.item-name { flex: 1; font-size: 13px; }

.amount-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-top: 1px solid #f0f0f0;
  padding-top: 16px;
}

.big { font-size: 22px; }

.refund-card { background: #fffaf5; border-color: #ffe3d0; }
</style>
