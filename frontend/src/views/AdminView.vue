<template>
  <div class="page-container">
    <h2 class="page-title">运营后台 <span class="sub">（交易域治理：对账 / 秒杀管理 / 稳定性演练）</span></h2>

    <el-tabs v-model="tab">
      <!-- ============ 数据总览 ============ -->
      <el-tab-pane label="数据总览" name="overview">
        <div class="stat-grid">
          <div class="stat-card"><div class="stat-num">{{ overview.todayOrders }}</div><div class="stat-label">今日订单数</div></div>
          <div class="stat-card"><div class="stat-num">{{ overview.waitPayOrders }}</div><div class="stat-label">待支付订单</div></div>
          <div class="stat-card"><div class="stat-num price">¥{{ overview.todayPayAmount }}</div><div class="stat-label">今日支付金额</div></div>
          <div class="stat-card"><div class="stat-num">{{ overview.pendingRefunds }}</div><div class="stat-label">待审核售后</div></div>
          <div class="stat-card"><div class="stat-num warn">{{ overview.openDiffs }}</div><div class="stat-label">未处理对账差异</div></div>
          <div class="stat-card"><div class="stat-num warn">{{ overview.deadMessages }}</div><div class="stat-label">死信消息</div></div>
        </div>
      </el-tab-pane>

      <!-- ============ 秒杀管理 ============ -->
      <el-tab-pane label="秒杀活动管理" name="seckill">
        <el-form inline class="create-form">
          <el-form-item label="活动名称"><el-input v-model="skForm.name" placeholder="双12 手机秒杀专场" /></el-form-item>
          <el-form-item label="商品ID"><el-input v-model="skForm.productId" style="width: 90px" /></el-form-item>
          <el-form-item label="秒杀价"><el-input v-model="skForm.seckillPrice" style="width: 100px" /></el-form-item>
          <el-form-item label="库存"><el-input v-model="skForm.stockTotal" style="width: 80px" /></el-form-item>
          <el-form-item label="开始时间"><el-date-picker v-model="skForm.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
          <el-form-item label="结束时间"><el-date-picker v-model="skForm.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
          <el-form-item><el-button type="danger" @click="createSeckill">创建活动（自动预热 Redis）</el-button></el-form-item>
        </el-form>
        <el-table :data="activities" style="width: 100%">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="name" label="活动名称" />
          <el-table-column prop="productTitle" label="商品" />
          <el-table-column prop="seckillPrice" label="秒杀价" width="90" />
          <el-table-column prop="remaining" label="剩余库存" width="90" />
          <el-table-column prop="stockTotal" label="总库存" width="80" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'info' : 'warning'">
                {{ row.status === 0 ? '未开始' : row.status === 1 ? '进行中' : '已结束' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ============ 对账中心 ============ -->
      <el-tab-pane label="对账中心" name="recon">
        <div class="recon-actions">
          <el-button type="primary" @click="runRecon">立即执行对账（平台流水 vs 渠道账单）</el-button>
          <span class="hint">每日 02:00 自动执行 T+1 对账 · 差异三类：平台有渠道无 / 渠道有平台无 / 金额不一致</span>
        </div>
        <el-table :data="reconTasks" style="width: 100%" @row-click="loadDiffs">
          <el-table-column prop="id" label="任务ID" width="70" />
          <el-table-column prop="bizDate" label="对账日期" width="110" />
          <el-table-column prop="totalCount" label="核对笔数" width="90" />
          <el-table-column label="差异笔数" width="90">
            <template #default="{ row }">
              <b :style="{ color: row.diffCount > 0 ? '#ff0036' : '#67c23a' }">{{ row.diffCount }}</b>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 2 ? 'success' : row.status === 3 ? 'danger' : 'warning'">
                {{ row.status === 1 ? '进行中' : row.status === 2 ? '完成' : '失败' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="errorMsg" label="错误信息" />
        </el-table>

        <h4 class="diff-title" v-if="currentTask">任务 #{{ currentTask }} 差异明细</h4>
        <el-table :data="diffs" style="width: 100%">
          <el-table-column prop="bizKey" label="业务键（渠道交易号）" width="200" />
          <el-table-column label="差异类型" width="140">
            <template #default="{ row }">
              <el-tag :type="diffTypeTag(row.diffType)">{{ diffTypeText(row.diffType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="platformAmount" label="平台金额" width="110" />
          <el-table-column prop="channelAmount" label="渠道金额" width="110" />
          <el-table-column label="处理状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
                {{ row.status === 1 ? '已处理' : '待处理' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="handleRemark" label="处理备注" />
          <el-table-column label="操作" width="110">
            <template #default="{ row }">
              <el-button v-if="row.status === 0" size="small" @click="handleDiff(row)">标记处理</el-button>
            </template>
          </el-table-column>
        </el-table>

        <!-- 死信消息（人工介入） -->
        <h4 class="diff-title">死信消息（重试 5 次仍失败，需人工介入）</h4>
        <el-table :data="deadMessages" style="width: 100%">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="topic" label="主题" width="180" />
          <el-table-column prop="bizKey" label="业务键" width="200" />
          <el-table-column prop="lastError" label="失败原因" />
          <el-table-column label="操作" width="110">
            <template #default="{ row }">
              <el-button size="small" type="primary" @click="requeue(row)">重新投递</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- ============ 稳定性演练 ============ -->
      <el-tab-pane label="稳定性演练（混沌工程）" name="chaos">
        <el-alert type="warning" :closable="false" show-icon class="tip"
                  title="大促前故障演练：注入故障验证系统韧性 —— 营销故障验证熔断降级、金额篡改验证资损防控拒付、渠道故障验证重试。" />

        <div class="chaos-card">
          <h4>营销服务故障 <el-tag size="small" :type="chaos.couponFail ? 'danger' : 'success'">{{ chaos.couponFail ? '故障中' : '正常' }}</el-tag></h4>
          <p class="chaos-desc">注入后下单将触发营销熔断，降级为"无优惠下单"，核心链路不受影响（连续 5 次失败熔断打开，60s 冷却后半开探测）。</p>
          <el-button :type="chaos.couponFail ? 'success' : 'danger'" @click="toggleCouponChaos">
            {{ chaos.couponFail ? '恢复营销服务' : '注入营销故障' }}
          </el-button>
        </div>

        <div class="chaos-card">
          <h4>支付渠道故障 <el-tag size="small" :type="chaos.paymentFailRate > 0 ? 'danger' : 'success'">{{ chaos.paymentFailRate > 0 ? chaos.paymentFailRate + '% 故障率' : '正常' }}</el-tag></h4>
          <p class="chaos-desc">按比例注入支付失败，验证支付重试与失败状态处理。</p>
          <el-radio-group v-model="failRate" @change="setPaymentChaos">
            <el-radio-button :value="0">0%</el-radio-button>
            <el-radio-button :value="30">30%</el-radio-button>
            <el-radio-button :value="100">100%</el-radio-button>
          </el-radio-group>
        </div>

        <div class="chaos-card">
          <h4>支付金额篡改 <el-tag size="small" :type="chaos.paymentAmountTamper ? 'danger' : 'success'">{{ chaos.paymentAmountTamper ? '篡改中' : '正常' }}</el-tag></h4>
          <p class="chaos-desc">模拟渠道账单错误：回调金额改为 0.01 元。系统将拒绝入账并告警，对账中心会出现"渠道有平台无"差异 —— 资损防控完整闭环。</p>
          <el-button :type="chaos.paymentAmountTamper ? 'success' : 'danger'" @click="toggleTamper">
            {{ chaos.paymentAmountTamper ? '恢复正常金额' : '注入金额篡改' }}
          </el-button>
        </div>

        <div class="chaos-reset">
          <el-button type="primary" @click="resetChaos">一键恢复全部</el-button>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../api'

const tab = ref('overview')
const overview = ref({})
const activities = ref([])
const reconTasks = ref([])
const diffs = ref([])
const currentTask = ref(null)
const deadMessages = ref([])
const chaos = ref({ couponFail: false, paymentFailRate: 0, paymentAmountTamper: false })
const failRate = ref(0)

const skForm = ref({
  name: '', productId: '', seckillPrice: '', stockTotal: '10',
  startTime: '', endTime: ''
})

function diffTypeText(t) {
  return { 1: '平台有渠道无', 2: '渠道有平台无', 3: '金额不一致' }[t] || '未知'
}

function diffTypeTag(t) {
  return { 1: 'warning', 2: 'danger', 3: 'danger' }[t] || 'info'
}

async function loadOverview() {
  overview.value = await api.adminOverview()
}

async function loadSeckill() {
  activities.value = await api.seckillList()
}

async function loadRecon() {
  const r = await api.adminReconTasks({ page: 1, size: 10 })
  reconTasks.value = r.records
  deadMessages.value = await api.adminDeadMessages()
}

async function loadDiffs(row) {
  currentTask.value = row.id
  const r = await api.adminReconDiffs({ taskId: row.id, page: 1, size: 20 })
  diffs.value = r.records
}

async function loadChaos() {
  chaos.value = await api.adminChaosStatus()
  failRate.value = chaos.value.paymentFailRate
}

onMounted(async () => {
  loadOverview(); loadSeckill(); loadRecon(); loadChaos()
})

async function createSeckill() {
  if (!skForm.value.name || !skForm.value.productId || !skForm.value.seckillPrice
      || !skForm.value.startTime || !skForm.value.endTime) {
    ElMessage.warning('请填写完整活动信息')
    return
  }
  await api.adminCreateSeckill({
    name: skForm.value.name,
    productId: Number(skForm.value.productId),
    seckillPrice: Number(skForm.value.seckillPrice),
    stockTotal: Number(skForm.value.stockTotal),
    startTime: skForm.value.startTime,
    endTime: skForm.value.endTime
  })
  ElMessage.success('活动创建成功，Redis 库存已预热')
  loadSeckill()
}

async function runRecon() {
  await api.adminReconRun()
  ElMessage.success('对账完成')
  loadRecon()
  loadOverview()
}

async function handleDiff(row) {
  const { value } = await ElMessageBox.prompt('填写处理备注', '处理差异', {
    inputValue: '已与渠道核对，人工确认', confirmButtonText: '确认处理'
  })
  if (value) {
    await api.adminHandleDiff(row.id, value)
    loadDiffs({ id: currentTask.value })
  }
}

async function requeue(row) {
  await api.adminRequeue(row.id)
  ElMessage.success('已重新投递')
  loadRecon()
}

async function toggleCouponChaos() {
  await api.adminChaosCoupon(!chaos.value.couponFail)
  loadChaos()
}

async function setPaymentChaos(v) {
  await api.adminChaosPayment({ failRate: v })
  loadChaos()
}

async function toggleTamper() {
  await api.adminChaosPayment({ tamper: !chaos.value.paymentAmountTamper })
  loadChaos()
}

async function resetChaos() {
  await api.adminChaosReset()
  ElMessage.success('全部故障注入已恢复')
  loadChaos()
}
</script>

<style scoped>
.sub { font-size: 13px; color: #999; font-weight: 400; }

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 16px;
}

.stat-card {
  background: #fff;
  border-radius: 10px;
  padding: 22px;
  text-align: center;
}

.stat-num { font-size: 28px; font-weight: 700; }

.stat-num.warn { color: #ff0036; }

.stat-label { color: #999; font-size: 13px; margin-top: 8px; }

.create-form { background: #fff; border-radius: 10px; padding: 16px; margin-bottom: 16px; }

.recon-actions { display: flex; align-items: center; gap: 16px; margin-bottom: 16px; }

.hint { color: #999; font-size: 12px; }

.diff-title { margin: 20px 0 10px; }

.chaos-card {
  background: #fff;
  border-radius: 10px;
  padding: 20px;
  margin-bottom: 16px;
}

.chaos-desc { color: #888; font-size: 13px; margin: 10px 0 14px; line-height: 1.7; }

.chaos-reset { text-align: center; margin-top: 24px; }

.tip { margin-bottom: 16px; }
</style>
