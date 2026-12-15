<template>
  <div class="page-container" v-if="loaded">
    <h2 class="page-title">确认订单</h2>

    <!-- 收货地址 -->
    <div class="section">
      <div class="section-title">收货信息</div>
      <el-form :model="form" label-width="80px" class="addr-form">
        <el-form-item label="收货人"><el-input v-model="form.receiverName" placeholder="张三" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.receiverPhone" placeholder="13800138000" /></el-form-item>
        <el-form-item label="收货地址">
          <el-input v-model="form.receiverAddress" placeholder="浙江省杭州市西湖区文一西路 100 号" />
        </el-form-item>
        <el-form-item label="订单备注"><el-input v-model="form.remark" placeholder="选填，给商家留言" /></el-form-item>
      </el-form>
    </div>

    <!-- 商品清单 -->
    <div class="section">
      <div class="section-title">商品清单</div>
      <div v-for="item in items" :key="item.productId" class="item-row">
        <img :src="item.image" />
        <div class="item-title">{{ item.title }}</div>
        <span>× {{ item.quantity }}</span>
        <span class="price">¥{{ item.subtotal }}</span>
      </div>
    </div>

    <!-- 优惠券（可用券展示；营销故障时下单自动降级为无优惠） -->
    <div class="section">
      <div class="section-title">优惠券</div>
      <el-radio-group v-model="selectedCoupon">
        <el-radio :value="null" label="不使用优惠券" border class="coupon-radio" />
        <el-radio v-for="c in usableCoupons" :key="c.userCouponId" :value="c.userCouponId"
                  :label="c.userCouponId" border class="coupon-radio"
                  :disabled="totalAmount < c.thresholdAmount">
          {{ c.name }}（满{{ c.thresholdAmount }}减{{ c.discountAmount }}）
          <span v-if="totalAmount < c.thresholdAmount" class="hint">未达门槛</span>
        </el-radio>
      </el-radio-group>
    </div>

    <!-- 提交栏 -->
    <div class="submit-bar">
      <span>共 {{ totalCount }} 件，商品总额：<b>¥{{ totalAmount }}</b>
        优惠：<b class="discount">-¥{{ discountAmount }}</b></span>
      <span class="pay-amount">应付：<span class="price total-price">¥{{ payAmount }}</span></span>
      <el-button type="danger" size="large" round :loading="submitting" @click="submit">
        提交订单（防重 + 幂等 + 限流保护）
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'

const route = useRoute()
const router = useRouter()
const loaded = ref(false)
const submitting = ref(false)

const form = ref({ receiverName: '张三', receiverPhone: '13800138000', receiverAddress: '浙江省杭州市西湖区文一西路 100 号', remark: '' })
const items = ref([])
const usableCoupons = ref([])
const selectedCoupon = ref(null)
let orderToken = ''

const totalAmount = computed(() => items.value.reduce((s, i) => s + Number(i.subtotal), 0))
const totalCount = computed(() => items.value.reduce((s, i) => s + i.quantity, 0))
const discountAmount = computed(() => {
  const c = usableCoupons.value.find(c => c.userCouponId === selectedCoupon.value)
  return c ? c.discountAmount : 0
})
const payAmount = computed(() => (totalAmount.value - discountAmount.value).toFixed(2))

onMounted(async () => {
  if (route.query.cartItemIds) {
    // 购物车结算：取勾选的购物车项
    const cartItems = await api.cartList()
    const ids = route.query.cartItemIds.split(',').map(Number)
    items.value = cartItems.filter(i => ids.includes(i.id)).map(i => ({
      productId: i.productId, image: i.image, title: i.title,
      quantity: i.quantity, price: i.price,
      subtotal: (Number(i.price) * i.quantity).toFixed(2)
    }))
  } else if (route.query.productId) {
    // 立即购买
    const p = await api.product(route.query.productId)
    const qty = Number(route.query.quantity || 1)
    items.value = [{
      productId: p.id, image: p.mainImage, title: p.title,
      quantity: qty, price: p.price, subtotal: (Number(p.price) * qty).toFixed(2)
    }]
  }
  if (!items.value.length) {
    ElMessage.warning('请先选择商品')
    router.push('/')
    return
  }
  // 可用券（未使用）
  usableCoupons.value = await api.myCoupons(1)
  // 防重 token
  orderToken = await api.orderToken()
  loaded.value = true
})

async function submit() {
  if (!form.value.receiverName || !form.value.receiverPhone || !form.value.receiverAddress) {
    ElMessage.warning('请填写完整收货信息')
    return
  }
  submitting.value = true
  try {
    const payload = {
      token: orderToken,
      userCouponId: selectedCoupon.value,
      receiverName: form.value.receiverName,
      receiverPhone: form.value.receiverPhone,
      receiverAddress: form.value.receiverAddress,
      remark: form.value.remark
    }
    if (route.query.cartItemIds) {
      payload.cartItemIds = route.query.cartItemIds.split(',').map(Number)
    } else {
      payload.productId = Number(route.query.productId)
      payload.quantity = Number(route.query.quantity || 1)
    }
    const orderNo = await api.orderCreate(payload)
    ElMessage.success('下单成功，正在跳转支付...')
    router.push(`/pay/${orderNo}`)
  } catch (e) {
    // 重复提交等场景：刷新 token 允许重新提交
    orderToken = await api.orderToken().catch(() => '')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.page-title { margin-bottom: 16px; }

.section {
  background: #fff;
  border-radius: 10px;
  padding: 20px;
  margin-bottom: 16px;
}

.section-title {
  font-weight: 700;
  margin-bottom: 14px;
  padding-left: 10px;
  border-left: 4px solid var(--mall-orange);
}

.addr-form { max-width: 560px; }

.item-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 0;
  border-bottom: 1px solid #f7f7f7;
}

.item-row img { width: 60px; height: 60px; border-radius: 6px; }

.item-title { flex: 1; font-size: 13px; }

.coupon-radio { margin: 0 12px 12px 0; }

.hint { color: #bbb; font-size: 12px; }

.submit-bar {
  background: #fff;
  border-radius: 10px;
  padding: 18px 24px;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 20px;
  position: sticky;
  bottom: 12px;
  box-shadow: 0 -2px 12px rgba(0,0,0,.05);
}

.discount { color: var(--mall-orange); }

.total-price { font-size: 26px; }
</style>
