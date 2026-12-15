<template>
  <div class="app">
    <!-- 顶部导航（参考淘宝风格） -->
    <header class="header">
      <div class="header-inner">
        <router-link to="/" class="logo">淘商城<span class="logo-sub">交易系统演示</span></router-link>
        <div class="search-box">
          <input v-model="keyword" placeholder="搜索商品，如：茅台 / 吹风机" @keyup.enter="doSearch" />
          <button @click="doSearch">搜索</button>
        </div>
        <nav class="nav">
          <router-link to="/seckill" class="nav-seckill">⚡ 限时秒杀</router-link>
          <router-link to="/coupon">领券中心</router-link>
          <router-link to="/orders">我的订单</router-link>
          <router-link to="/refund">退款/售后</router-link>
          <router-link to="/cart" class="cart-link">
            购物车
            <el-badge v-if="cart.count > 0" :value="cart.count" class="cart-badge" />
          </router-link>
          <router-link to="/admin">运营后台</router-link>
          <span class="user">👤 张三</span>
        </nav>
      </div>
    </header>

    <main>
      <router-view />
    </main>

    <footer class="footer">
      <p>淘商城 · 电商交易系统演示项目 —— 覆盖订单状态机 / 防超卖 / 分布式事务 / 幂等防重 / 对账 / 秒杀 / 限流熔断</p>
    </footer>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useCartStore } from './stores/cart'

const router = useRouter()
const cart = useCartStore()
const keyword = ref('')

onMounted(() => cart.refresh())

function doSearch() {
  router.push({ name: 'home', query: { keyword: keyword.value } })
}
</script>

<style scoped>
.header {
  background: linear-gradient(180deg, #ff6a2b 0%, #ff5000 100%);
  position: sticky;
  top: 0;
  z-index: 100;
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  padding: 10px 16px;
  gap: 24px;
}

.logo {
  color: #fff;
  font-size: 24px;
  font-weight: 800;
  text-decoration: none;
  white-space: nowrap;
}

.logo-sub {
  font-size: 12px;
  font-weight: 400;
  margin-left: 6px;
  opacity: .85;
}

.search-box {
  flex: 1;
  display: flex;
  max-width: 440px;
}

.search-box input {
  flex: 1;
  border: none;
  padding: 8px 12px;
  border-radius: 20px 0 0 20px;
  outline: none;
  font-size: 13px;
}

.search-box button {
  border: none;
  background: #fff;
  color: var(--mall-orange);
  padding: 0 20px;
  border-radius: 0 20px 20px 0;
  cursor: pointer;
  font-weight: 600;
}

.nav {
  display: flex;
  gap: 18px;
  align-items: center;
  font-size: 14px;
}

.nav a {
  color: #fff;
  text-decoration: none;
  white-space: nowrap;
}

.nav a:hover { opacity: .8; }

.nav-seckill {
  background: #ffd900;
  color: #e02300 !important;
  padding: 3px 10px;
  border-radius: 12px;
  font-weight: 700;
}

.cart-link { display: flex; align-items: center; gap: 2px; }

.cart-badge { margin-left: 4px; }

.user { color: #fff; opacity: .9; }

.footer {
  text-align: center;
  padding: 24px;
  color: #999;
  font-size: 12px;
  border-top: 1px solid var(--mall-border);
  margin-top: 32px;
  background: #fff;
}
</style>
