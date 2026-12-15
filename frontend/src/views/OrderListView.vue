<template>
  <div class="page-container">
    <h2 class="page-title">我的订单</h2>
    <el-tabs v-model="activeTab" @tab-change="load">
      <el-tab-pane v-for="tab in tabs" :key="tab.value" :label="tab.label" :name="String(tab.value)" />
    </el-tabs>

    <div v-if="orders.length" class="order-list">
      <div v-for="vo in orders" :key="vo.order.orderNo" class="order-card">
        <div class="order-head">
          <span class="order-no">订单号：{{ vo.order.orderNo }}</span>
          <span class="order-time">{{ vo.order.createdAt }}</span>
          <span class="order-source" v-if="vo.order.source === 2">
            <span class="mall-tag">秒杀</span>
          </span>
          <el-tag :type="statusTagType(vo.order.status)" class="status-tag">
            {{ statusText(vo.order.status) }}
          </el-tag>
        </div>
        <div class="order-body" @click="$router.push(`/order/${vo.order.orderNo}`)">
          <div v-for="item in vo.items" :key="item.id" class="order-item">
            <img :src="item.productImage" />
            <div class="item-name">{{ item.productTitle }}</div>
            <span class="item-price">¥{{ item.price }} × {{ item.quantity }}</span>
          </div>
          <div class="order-amount">
            <div>共 {{ vo.items.length }} 种商品</div>
            <div>实付：<span class="price">¥{{ vo.order.payAmount }}</span></div>
          </div>
        </div>
        <div class="order-actions">
          <el-button v-if="vo.order.status === 10" size="small" type="danger" round
                     @click="goPay(vo)">去支付</el-button>
          <el-button v-if="vo.order.status === 10" size="small" round @click="cancel(vo)">取消订单</el-button>
          <el-button v-if="[20, 30, 40].includes(vo.order.status)" size="small" type="warning" round
                     @click="applyRefund(vo)">申请退款</el-button>
          <el-button size="small" round @click="$router.push(`/order/${vo.order.orderNo}`)">查看详情</el-button>
        </div>
      </div>
    </div>
    <el-empty v-else description="暂无订单" />

    <el-pagination v-if="total > 10" class="pager" background layout="prev, pager, next"
                   :total="total" :page-size="10" v-model:current-page="page" @current-change="load" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const router = useRouter()
const orders = ref([])
const total = ref(0)
const page = ref(1)
const activeTab = ref('')

const tabs = [
  { label: '全部订单', value: '' },
  { label: '待支付', value: 10 },
  { label: '待发货', value: 20 },
  { label: '运输中', value: 30 },
  { label: '待确认', value: 40 },
  { label: '交易成功', value: 50 },
  { label: '退款/售后', value: 70 }
]

const STATUS_TEXT = {
  10: '待支付', 20: '待发货', 30: '运输中', 40: '待确认',
  50: '交易成功', 60: '已关闭', 70: '退款中', 80: '已退款'
}

function statusText(s) { return STATUS_TEXT[s] || '未知' }

function statusTagType(s) {
  if (s === 10) return 'warning'
  if (s === 50) return 'success'
  if ([60, 80].includes(s)) return 'info'
  return 'danger'
}

async function load() {
  const params = { page: page.value, size: 10 }
  if (activeTab.value) params.status = Number(activeTab.value)
  const result = await api.orderPage(params)
  orders.value = result.records
  total.value = result.total
}

onMounted(load)

function goPay(vo) {
  router.push(`/pay/${vo.order.orderNo}`)
}

async function cancel(vo) {
  await ElMessageBox.confirm('确定取消该订单吗？取消后库存将自动回补', '取消订单', { type: 'warning' })
  await api.orderCancel(vo.order.orderNo)
  ElMessage.success('订单已取消，库存已回补')
  load()
}

async function applyRefund(vo) {
  const { value } = await ElMessageBox.prompt('请输入退款原因', '申请退款', {
    inputValue: '不想要了',
    confirmButtonText: '提交申请',
    cancelButtonText: '取消'
  })
  if (value) {
    await api.refundApply(vo.order.orderNo, value)
    ElMessage.success('退款申请已提交，系统将自动审核')
    load()
  }
}
</script>

<style scoped>
.page-title { margin-bottom: 8px; }

.order-list { display: flex; flex-direction: column; gap: 14px; }

.order-card { background: #fff; border-radius: 10px; padding: 16px 20px; }

.order-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f5f5f5;
  font-size: 13px;
}

.order-no { color: #666; }

.order-time { color: #999; flex: 1; }

.status-tag { margin-left: auto; }

.order-body { display: flex; cursor: pointer; padding: 12px 0; }

.order-item {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10px;
}

.order-item img { width: 56px; height: 56px; border-radius: 6px; }

.item-name { font-size: 13px; flex: 1; }

.item-price { color: #666; font-size: 13px; }

.order-amount { text-align: right; color: #999; font-size: 13px; }

.order-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 10px;
  border-top: 1px solid #f5f5f5;
}

.pager { margin-top: 20px; justify-content: center; }
</style>
