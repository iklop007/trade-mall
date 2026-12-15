<template>
  <div class="page-container">
    <el-tabs v-model="tab">
      <el-tab-pane label="领券中心" name="receive">
        <div class="coupon-grid">
          <div v-for="c in coupons" :key="c.id" class="coupon-card">
            <div class="coupon-left">
              <div class="coupon-amount">¥<b>{{ c.discountAmount }}</b></div>
              <div class="coupon-threshold">满 {{ c.thresholdAmount }} 可用</div>
            </div>
            <div class="coupon-right">
              <div class="coupon-name">{{ c.name }}</div>
              <div class="coupon-time">有效期至 {{ c.endTime.slice(0, 10) }}</div>
              <el-button type="danger" round size="small" @click="receive(c)">立即领取</el-button>
            </div>
          </div>
        </div>
      </el-tab-pane>
      <el-tab-pane label="我的优惠券" name="my">
        <el-table :data="myCoupons" style="width: 100%">
          <el-table-column prop="name" label="券名称" />
          <el-table-column label="面额">
            <template #default="{ row }">¥{{ row.discountAmount }}（满{{ row.thresholdAmount }}可用）</template>
          </el-table-column>
          <el-table-column label="状态">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="orderNo" label="关联订单" />
          <el-table-column prop="expireTime" label="过期时间" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../api'

const tab = ref('receive')
const coupons = ref([])
const myCoupons = ref([])

const STATUS = { 1: '未使用', 2: '已锁定', 3: '已使用', 4: '已过期' }

function statusText(s) { return STATUS[s] || '未知' }

function statusType(s) {
  return s === 1 ? 'success' : s === 2 ? 'warning' : 'info'
}

async function load() {
  coupons.value = await api.couponList()
  myCoupons.value = await api.myCoupons()
}

onMounted(load)

async function receive(c) {
  try {
    await api.couponReceive(c.id)
    ElMessage.success('领取成功')
    load()
  } catch (e) { /* 错误提示已由拦截器弹出 */ }
}
</script>

<style scoped>
.coupon-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
}

.coupon-card {
  display: flex;
  background: #fff;
  border-radius: 10px;
  overflow: hidden;
}

.coupon-left {
  width: 120px;
  background: linear-gradient(135deg, #ff6a2b, #ff5000);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 20px 0;
}

.coupon-amount { font-size: 14px; }

.coupon-amount b { font-size: 28px; }

.coupon-threshold { font-size: 12px; margin-top: 6px; opacity: .9; }

.coupon-right { flex: 1; padding: 16px; display: flex; flex-direction: column; gap: 8px; }

.coupon-name { font-weight: 700; }

.coupon-time { color: #999; font-size: 12px; }
</style>
