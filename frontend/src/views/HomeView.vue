<template>
  <div class="page-container">
    <!-- 秒杀 Banner（参考淘宝大促入口） -->
    <div class="seckill-banner" @click="$router.push('/seckill')">
      <div class="banner-left">
        <span class="flash-icon">⚡</span>
        <div>
          <div class="banner-title">限时秒杀 · 双12年终盛典</div>
          <div class="banner-sub">iPhone 16 Pro Max 秒杀价 ¥7999 · 飞天茅台 1499 抢购中</div>
        </div>
      </div>
      <el-button class="banner-btn" round>立即抢购</el-button>
    </div>

    <div class="home-layout">
      <!-- 左侧分类（参考京东/淘宝分类导航） -->
      <aside class="category-side">
        <div class="category-title">商品分类</div>
        <div :class="['category-item', !route.query.categoryId && !activeCategory && 'active']"
             @click="selectCategory(null)">全部</div>
        <div v-for="c in categories" :key="c.id"
             :class="['category-item', activeCategory === c.id && 'active']"
             @click="selectCategory(c.id)">{{ c.name }}</div>
      </aside>

      <!-- 商品网格 -->
      <div class="product-area">
        <div class="result-info">
          <template v-if="route.query.keyword">搜索 “{{ route.query.keyword }}” 结果：</template>
          <template v-else>{{ activeCategoryName }}：</template>
          <span class="count">共 {{ products.total }} 件商品</span>
        </div>
        <div v-if="products.records.length" class="product-grid">
          <div v-for="p in products.records" :key="p.id" class="product-card" @click="$router.push(`/product/${p.id}`)">
            <img :src="p.mainImage" :alt="p.title" />
            <div class="product-info">
              <div class="product-title">{{ p.title }}</div>
              <div class="sales">已售 {{ formatSales(p.sales) }} 件</div>
              <div class="card-footer">
                <span class="price"><span class="price-symbol">¥</span><span class="price-int">{{ p.price }}</span></span>
                <span v-if="p.availableStock <= 10 && p.availableStock > 0" class="stock-warn">仅剩{{ p.availableStock }}件</span>
                <span v-else-if="p.availableStock === 0" class="stock-empty">已售罄</span>
              </div>
            </div>
          </div>
        </div>
        <el-empty v-else description="没有找到相关商品" />
        <el-pagination v-if="products.total > 10" class="pager" background layout="prev, pager, next"
                       :total="products.total" :page-size="10" v-model:current-page="page"
                       @current-change="loadProducts" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRoute } from 'vue-router'
import api from '../api'

const route = useRoute()
const categories = ref([])
const products = ref({ records: [], total: 0 })
const activeCategory = ref(null)
const page = ref(1)

const activeCategoryName = computed(() => {
  const c = categories.value.find(c => c.id === activeCategory.value)
  return c ? c.name : '全部商品'
})

function formatSales(sales) {
  return sales >= 10000 ? (sales / 10000).toFixed(1) + '万' : sales
}

function selectCategory(id) {
  activeCategory.value = id
  page.value = 1
  loadProducts()
}

async function loadProducts() {
  const params = { page: page.value, size: 10 }
  if (activeCategory.value) params.categoryId = activeCategory.value
  if (route.query.keyword) params.keyword = route.query.keyword
  products.value = await api.products(params)
}

onMounted(async () => {
  categories.value = await api.categories()
  await loadProducts()
})
</script>

<style scoped>
.seckill-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: linear-gradient(90deg, #ff2d2d 0%, #ff6a00 100%);
  border-radius: 10px;
  padding: 18px 28px;
  margin-bottom: 16px;
  cursor: pointer;
}

.banner-left { display: flex; align-items: center; gap: 16px; }

.flash-icon { font-size: 36px; }

.banner-title { color: #ffd900; font-size: 20px; font-weight: 800; }

.banner-sub { color: #fff; font-size: 13px; margin-top: 4px; opacity: .9; }

.banner-btn { color: #e02300; font-weight: 700; }

.home-layout { display: flex; gap: 16px; }

.category-side {
  width: 160px;
  background: #fff;
  border-radius: 8px;
  padding: 12px 0;
  height: fit-content;
  position: sticky;
  top: 76px;
}

.category-title {
  font-weight: 700;
  padding: 4px 16px 10px;
  border-bottom: 1px solid var(--mall-border);
  margin-bottom: 6px;
}

.category-item {
  padding: 9px 16px;
  cursor: pointer;
  font-size: 14px;
  color: #555;
}

.category-item:hover { color: var(--mall-orange); }

.category-item.active {
  color: var(--mall-orange);
  background: #fff3ee;
  border-left: 3px solid var(--mall-orange);
  font-weight: 600;
}

.product-area { flex: 1; }

.result-info { padding: 4px 2px 12px; color: #666; font-size: 14px; }

.count { color: #999; font-size: 12px; }

.product-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
  gap: 14px;
}

.stock-warn { color: var(--mall-orange); font-size: 12px; }

.stock-empty { color: #999; font-size: 12px; }

.pager { margin-top: 20px; justify-content: center; }
</style>
