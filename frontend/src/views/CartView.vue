<template>
  <div class="page-container">
    <h2 class="page-title">我的购物车</h2>
    <div class="cart-card" v-if="items.length">
      <div class="cart-head">
        <el-checkbox :model-value="allChecked" @change="checkAll">全选</el-checkbox>
        <span class="col-title">商品信息</span>
        <span>单价</span>
        <span>数量</span>
        <span>小计</span>
        <span>操作</span>
      </div>
      <div v-for="item in items" :key="item.id" class="cart-row">
        <el-checkbox :model-value="item.checked === 1" @change="(v) => toggleCheck(item, v)" />
        <div class="item-info" @click="$router.push(`/product/${item.productId}`)">
          <img :src="item.image" />
          <div>
            <div class="item-title">{{ item.title }}</div>
            <div class="item-subtitle">{{ item.subtitle }}</div>
          </div>
        </div>
        <span class="price">¥{{ item.price }}</span>
        <el-input-number :model-value="item.quantity" :min="1" :max="99" size="small"
                         @change="(v) => updateQty(item, v)" />
        <span class="price">¥{{ item.subtotal }}</span>
        <el-button link type="danger" @click="removeItem(item)">删除</el-button>
      </div>
      <div class="cart-footer">
        <span>已选 <b>{{ checkedCount }}</b> 件，合计：</span>
        <span class="price total-price">¥{{ checkedTotal }}</span>
        <el-button type="danger" size="large" round :disabled="checkedCount === 0"
                   @click="goCheckout">去结算</el-button>
      </div>
    </div>
    <el-empty v-else description="购物车还是空的，去逛逛吧">
      <el-button type="primary" @click="$router.push('/')">去逛逛</el-button>
    </el-empty>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import { useCartStore } from '../stores/cart'

const router = useRouter()
const cartStore = useCartStore()
const items = ref([])

const checkedItems = computed(() => items.value.filter(i => i.checked === 1))
const checkedCount = computed(() => checkedItems.value.reduce((s, i) => s + i.quantity, 0))
const checkedTotal = computed(() => checkedItems.value.reduce((s, i) => s + Number(i.subtotal), 0).toFixed(2))
const allChecked = computed(() => items.value.length > 0 && checkedItems.value.length === items.value.length)

async function load() {
  items.value = await api.cartList()
}

onMounted(load)

async function checkAll(v) {
  for (const item of items.value) {
    await api.cartUpdate(item.id, { checked: v ? 1 : 0 })
  }
  load()
}

async function toggleCheck(item, v) {
  await api.cartUpdate(item.id, { checked: v ? 1 : 0 })
  load()
}

async function updateQty(item, v) {
  await api.cartUpdate(item.id, { quantity: v })
  load()
}

async function removeItem(item) {
  await api.cartRemove(item.id)
  load()
  cartStore.refresh()
}

function goCheckout() {
  const ids = checkedItems.value.map(i => i.id).join(',')
  router.push({ name: 'checkout', query: { cartItemIds: ids } })
}
</script>

<style scoped>
.page-title { margin-bottom: 16px; }

.cart-card { background: #fff; border-radius: 10px; padding: 20px; }

.cart-head, .cart-row {
  display: grid;
  grid-template-columns: 60px 1fr 100px 140px 100px 60px;
  align-items: center;
  gap: 8px;
}

.cart-head {
  color: #999;
  font-size: 13px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--mall-border);
}

.cart-row { padding: 16px 0; border-bottom: 1px solid #f5f5f5; }

.item-info { display: flex; gap: 12px; cursor: pointer; }

.item-info img { width: 70px; height: 70px; border-radius: 6px; }

.item-title { font-size: 13px; }

.item-subtitle { color: #999; font-size: 12px; margin-top: 6px; }

.cart-footer {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 12px;
  padding-top: 18px;
}

.total-price { font-size: 24px; }
</style>
