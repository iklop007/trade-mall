<template>
  <div class="pay-container" v-if="payment">
    <div class="pay-card">
      <div class="pay-title">收银台 <span class="mock-tag">模拟支付渠道（微信/支付宝/银联 模拟）</span></div>
      <div class="pay-amount">
        <span class="label">支付金额</span>
        <span class="price big">¥{{ payment.payAmount }}</span>
      </div>
      <div class="pay-order">订单号：{{ payment.orderNo }}　支付单号：{{ payment.payNo }}</div>

      <el-alert v-if="payment.status === 1" type="info" :closable="false" show-icon class="tip"
                title="模拟渠道将在 1 秒后异步回调，验证回调幂等与资损防控" />

      <el-button v-if="payment.status === 1" type="danger" size="large" round class="pay-btn"
                 :loading="paying" @click="doPay">立即支付（模拟）</el-button>

      <el-result v-else-if="payment.status === 2" icon="success" title="支付成功"
                 sub-title="订单已进入履约流程，即将发货">
        <template #extra>
          <el-button type="primary" @click="$router.push(`/order/${payment.orderNo}`)">查看订单</el-button>
        </template>
      </el-result>

      <el-result v-else-if="payment.status === 3" icon="error" title="支付失败"
                 sub-title="支付渠道暂时不可用（可能为混沌演练注入故障），请重试">
        <template #extra>
          <el-button type="primary" @click="doPay">重新支付</el-button>
        </template>
      </el-result>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'

const route = useRoute()
const payment = ref(null)
const paying = ref(false)
let pollTimer = null

// 路由参数为订单号（下单后跳转）或支付单号
async function load() {
  try {
    payment.value = await api.paymentGet(route.params.payNo)
  } catch (e) {
    // 可能是订单号：先拉起收银台
    try {
      payment.value = await api.paymentPay(route.params.payNo)
    } catch (e2) { /* 拦截器已提示 */ }
  }
}

onMounted(() => {
  load()
  // 轮询支付结果（生产为前端轮询 + 后端主动推送/长轮询）
  pollTimer = setInterval(async () => {
    if (payment.value && payment.value.status === 1) {
      try {
        payment.value = await api.paymentGet(payment.value.payNo)
      } catch (e) { /* 忽略轮询错误 */ }
    }
  }, 1500)
})

onUnmounted(() => clearInterval(pollTimer))

async function doPay() {
  paying.value = true
  try {
    const r = await api.mockPay(payment.value.payNo)
    ElMessage.info(r.message)
    // 等待回调处理
    setTimeout(async () => {
      payment.value = await api.paymentGet(payment.value.payNo)
    }, 2000)
  } catch (e) {
    // 支付失败（渠道故障演练）
    payment.value = await api.paymentGet(payment.value.payNo).catch(() => payment.value)
  } finally {
    paying.value = false
  }
}
</script>

<style scoped>
.pay-container {
  display: flex;
  justify-content: center;
  padding: 48px 16px;
}

.pay-card {
  background: #fff;
  border-radius: 12px;
  padding: 36px 48px;
  width: 480px;
  text-align: center;
}

.pay-title { font-size: 16px; font-weight: 700; margin-bottom: 24px; }

.mock-tag {
  font-size: 12px;
  color: #999;
  font-weight: 400;
  border: 1px dashed #ccc;
  padding: 2px 8px;
  border-radius: 10px;
  margin-left: 8px;
}

.pay-amount { display: flex; align-items: baseline; justify-content: center; gap: 12px; }

.label { color: #666; }

.big { font-size: 40px; }

.pay-order { color: #999; font-size: 12px; margin: 12px 0 24px; }

.tip { margin-bottom: 20px; text-align: left; }

.pay-btn { width: 100%; margin-bottom: 16px; }
</style>
