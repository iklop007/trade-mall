<template>
  <div class="page-container" v-if="product">
    <el-breadcrumb separator="/" class="crumbs">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product.title }}</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="detail-card">
      <img :src="product.mainImage" class="detail-img" />
      <div class="detail-info">
        <h1 class="detail-title">{{ product.title }}</h1>
        <p class="detail-subtitle">{{ product.subtitle }}</p>
        <div class="detail-price-row">
          <span class="price detail-price"><span class="price-symbol">¥</span><span class="price-big">{{ product.price }}</span></span>
          <span v-if="product.originalPrice > product.price" class="original-price">¥{{ product.originalPrice }}</span>
        </div>
        <div class="detail-meta">
          <div>销量：<b>{{ product.sales }}</b> 件</div>
          <div>库存：<b>{{ product.availableStock }}</b> 件 <el-tag v-if="product.availableStock <= 10 && product.availableStock > 0" type="warning" size="small">库存紧张</el-tag></div>
          <div>服务：正品保障 · 7天无理由退货 · 极速退款</div>
        </div>
        <div class="detail-desc">{{ product.detail }}</div>
        <div class="buy-row">
          <el-input-number v-model="quantity" :min="1" :max="99" size="large" />
          <el-button size="large" type="warning" round @click="addCart">加入购物车</el-button>
          <el-button size="large" type="danger" round @click="buyNow">立即购买</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'
import { useCartStore } from '../stores/cart'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()
const product = ref(null)
const quantity = ref(1)

onMounted(async () => {
  product.value = await api.product(route.params.id)
})

async function addCart() {
  await api.cartAdd(product.value.id, quantity.value)
  ElMessage.success('已加入购物车')
  cartStore.refresh()
}

function buyNow() {
  router.push({
    name: 'checkout',
    query: { productId: product.value.id, quantity: quantity.value }
  })
}
</script>

<style scoped>
.crumbs { margin-bottom: 14px; }

.detail-card {
  background: #fff;
  border-radius: 10px;
  padding: 28px;
  display: flex;
  gap: 36px;
}

.detail-img { width: 360px; height: 360px; border-radius: 8px; }

.detail-info { flex: 1; }

.detail-title { font-size: 20px; margin-bottom: 8px; }

.detail-subtitle { color: #ff5000; font-size: 14px; margin-bottom: 16px; }

.detail-price-row {
  background: #fff3ee;
  padding: 14px;
  border-radius: 8px;
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 16px;
}

.price-big { font-size: 30px; }

.detail-meta { display: flex; gap: 28px; color: #666; font-size: 13px; margin-bottom: 14px; }

.detail-desc { color: #888; font-size: 13px; line-height: 1.8; border-top: 1px dashed #eee; padding-top: 14px; }

.buy-row { margin-top: 26px; display: flex; gap: 14px; align-items: center; }
</style>
