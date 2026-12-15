<template>
  <div class="page-container">
    <h2 class="page-title">退款/售后</h2>
    <el-alert type="info" :closable="false" show-icon class="tip"
              title="退款流程：申请 → 订单置为退款中（阻断发货/重复申请）→ 系统自动审核 → 原路退款 → 库存回补。已发货订单退货入库，未发货订单释放预扣库存。" />

    <el-table :data="refunds" style="width: 100%" class="table-card">
      <el-table-column prop="refundNo" label="售后单号" width="200" />
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column label="退款金额">
        <template #default="{ row }"><span class="price">¥{{ row.refundAmount }}</span></template>
      </el-table-column>
      <el-table-column prop="reason" label="退款原因" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 4 ? 'success' : row.status === 3 ? 'info' : 'warning'">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="auditRemark" label="审核备注" />
      <el-table-column prop="createdAt" label="申请时间" width="170" />
      <el-table-column label="操作" width="130">
        <template #default="{ row }">
          <el-button size="small" round @click="$router.push(`/order/${row.orderNo}`)">查看订单</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination v-if="total > 10" class="pager" background layout="prev, pager, next"
                   :total="total" :page-size="10" v-model:current-page="page" @current-change="load" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../api'

const refunds = ref([])
const total = ref(0)
const page = ref(1)

const TEXT = { 1: '申请中', 2: '已同意', 3: '已拒绝', 4: '退款成功', 5: '退款失败' }
function statusText(s) { return TEXT[s] || '未知' }

async function load() {
  const result = await api.refundPage({ page: page.value, size: 10 })
  refunds.value = result.records
  total.value = result.total
}

onMounted(load)
</script>

<style scoped>
.page-title { margin-bottom: 14px; }

.tip { margin-bottom: 14px; }

.table-card { background: #fff; border-radius: 10px; padding: 8px; }

.pager { margin-top: 20px; justify-content: center; }
</style>
