<template>
  <div class="page-container">
    <div class="seckill-head">
      <h2>⚡ 限时秒杀</h2>
      <p>Redis Lua 原子扣减 + DB 兜底防超卖 · 一人一单防重 · 滑动窗口限流 · 异步下单削峰</p>
    </div>

    <div class="activity-grid">
      <div v-for="a in activities" :key="a.id" class="activity-card">
        <img :src="a.productImage" />
        <div class="activity-info">
          <div class="activity-name">{{ a.name }}</div>
          <div class="product-title">{{ a.productTitle }}</div>
          <div class="price-row">
            <span class="price seckill-price">¥{{ a.seckillPrice }}</span>
            <span class="original-price">¥{{ a.productPrice }}</span>
          </div>
          <div class="stock-bar">
            <el-progress :percentage="progress(a)" :stroke-width="10" :show-text="false" />
            <div class="stock-text">
              剩余 <b class="remaining">{{ a.remaining }}</b> 件 / 共 {{ a.stockTotal }} 件
            </div>
          </div>
          <div class="time-row">
            <template v-if="a.status === 1">
              <span class="time-label">距结束</span>
              <b class="countdown">{{ countdown(a.endTime) }}</b>
            </template>
            <span v-else-if="a.status === 0" class="not-start">即将开始：{{ a.startTime }}</span>
            <span v-else class="ended">已结束</span>
          </div>
          <el-button v-if="a.status === 1" type="danger" round class="buy-btn"
                     :disabled="a.remaining <= 0" :loading="buyingId === a.id"
                     @click="buy(a)">
            {{ a.remaining <= 0 ? '已售罄' : '立即抢购' }}
          </el-button>
        </div>
      </div>
    </div>

    <el-empty v-if="!activities.length" description="暂无秒杀活动" />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../api'

const activities = ref([])
const buyingId = ref(null)
let timer = null

function progress(a) {
  return Math.round(((a.stockTotal - a.remaining) / a.stockTotal) * 100)
}

function countdown(endTime) {
  const diff = new Date(endTime.replace(' ', 'T')).getTime() - Date.now()
  if (diff <= 0) return '00:00:00'
  const h = String(Math.floor(diff / 3600000)).padStart(2, '0')
  const m = String(Math.floor(diff % 3600000 / 60000)).padStart(2, '0')
  const s = String(Math.floor(diff % 60000 / 1000)).padStart(2, '0')
  return `${h}:${m}:${s}`
}

async function load() {
  activities.value = await api.seckillList()
}

onMounted(() => {
  load()
  timer = setInterval(() => load(), 5000)
})

onUnmounted(() => clearInterval(timer))

async function buy(a) {
  buyingId.value = a.id
  try {
    const r = await api.seckillBuy(a.id)
    ElMessage.success(r.message)
    load()
  } catch (e) {
    // 已售罄/重复抢购/限流提示由拦截器弹出
  } finally {
    buyingId.value = null
  }
}
</script>

<style scoped>
.seckill-head {
  background: linear-gradient(90deg, #ff2d2d, #ff6a00);
  color: #fff;
  border-radius: 10px;
  padding: 18px 24px;
  margin-bottom: 16px;
}

.seckill-head p { font-size: 12px; opacity: .9; margin-top: 6px; }

.activity-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
}

.activity-card {
  background: #fff;
  border-radius: 10px;
  overflow: hidden;
  display: flex;
}

.activity-card img {
  width: 160px;
  height: 160px;
  object-fit: cover;
}

.activity-info { flex: 1; padding: 14px; display: flex; flex-direction: column; gap: 8px; }

.activity-name { font-size: 12px; color: #ff5000; font-weight: 600; }

.seckill-price { font-size: 24px; }

.stock-bar { margin: 4px 0; }

.stock-text { font-size: 12px; color: #999; margin-top: 4px; }

.remaining { color: #ff5000; }

.time-row { font-size: 13px; }

.time-label { color: #999; margin-right: 6px; }

.countdown { color: #ff0036; font-size: 16px; letter-spacing: 1px; }

.not-start, .ended { color: #999; }

.buy-btn { margin-top: auto; }
</style>
