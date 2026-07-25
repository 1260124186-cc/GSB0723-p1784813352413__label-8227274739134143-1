<template>
  <!-- 数据统计大屏页面 -->
  <div class="statistics-page">
    <!-- 顶部标题栏 -->
    <div class="header-bar">
      <h1 class="page-title">
        <el-icon :size="28"><TrendCharts /></el-icon>
        隐患排查数据统计大屏
      </h1>
      <div class="header-info">
        <span class="update-time">数据更新时间: {{ currentTime }}</span>
        <el-button type="primary" @click="loadData" :loading="loading">
          <el-icon><Refresh /></el-icon>
          刷新数据
        </el-button>
      </div>
    </div>

    <!-- 全局空状态 -->
    <div v-if="isEmpty && !loading" class="empty-state">
      <el-empty description="暂无统计数据">
        <el-button type="primary" @click="loadData">刷新数据</el-button>
      </el-empty>
    </div>

    <!-- 有数据时显示内容 -->
    <template v-else>
      <!-- 停工窗口统计 -->
      <div v-if="shutdownStats.length > 0" class="shutdown-section">
        <h2 class="section-title">停工窗口隐患统计</h2>
        <el-row :gutter="20">
          <el-col :span="24">
            <div class="card">
              <el-table :data="shutdownStats" stripe>
                <el-table-column prop="windowNo" label="窗口编号" width="220" />
                <el-table-column prop="deviceName" label="装置" width="140" />
                <el-table-column prop="totalCount" label="总数" width="80" align="center" />
                <el-table-column prop="rectifyingCount" label="整改中" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag type="warning" size="small">{{ row.rectifyingCount }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="recheckingCount" label="待复核" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag type="danger" size="small">{{ row.recheckingCount }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="acceptingCount" label="待验收" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag size="small">{{ row.acceptingCount }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="completedCount" label="已完成" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag type="success" size="small">{{ row.completedCount }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="highRiskCount" label="高风险" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag type="danger" size="small" effect="dark">{{ row.highRiskCount }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="overdueCount" label="逾期" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag v-if="row.overdueCount > 0" type="danger" size="small">{{ row.overdueCount }}</el-tag>
                    <span v-else class="text-muted">0</span>
                  </template>
                </el-table-column>
                <el-table-column prop="focusTrackCount" label="重点跟踪" width="100" align="center">
                  <template #default="{ row }">
                    <el-tag v-if="row.focusTrackCount > 0" type="warning" size="small" effect="dark">{{ row.focusTrackCount }}</el-tag>
                    <span v-else class="text-muted">0</span>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </el-col>
        </el-row>
      </div>

      <!-- 核心指标卡片 -->
      <el-row :gutter="20" class="stat-cards">
        <el-col :span="6">
          <div class="stat-card total">
            <div class="stat-icon">
              <el-icon :size="40"><Warning /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.basic?.total || 0 }}</div>
              <div class="stat-label">隐患总数</div>
            </div>
            <div class="stat-trend">
              <span class="trend-up">今日新增: {{ stats.basic?.todayNew || 0 }}</span>
            </div>
          </div>
        </el-col>

        <el-col :span="6">
          <div class="stat-card pending">
            <div class="stat-icon">
              <el-icon :size="40"><Clock /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.basic?.pending || 0 }}</div>
              <div class="stat-label">待处理</div>
            </div>
            <div class="stat-trend">
              <span class="trend-warning">需要关注</span>
            </div>
          </div>
        </el-col>

        <el-col :span="6">
          <div class="stat-card processing">
            <div class="stat-icon">
              <el-icon :size="40"><Loading /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.basic?.processing || 0 }}</div>
              <div class="stat-label">处理中</div>
            </div>
            <div class="stat-trend">
              <span class="trend-info">正在推进</span>
            </div>
          </div>
        </el-col>

        <el-col :span="6">
          <div class="stat-card closed">
            <div class="stat-icon">
              <el-icon :size="40"><CircleCheck /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.basic?.closed || 0 }}</div>
              <div class="stat-label">已闭环</div>
            </div>
            <div class="stat-trend">
              <span class="trend-up">今日闭环: {{ stats.basic?.todayClosed || 0 }}</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 整改率展示 -->
      <el-row :gutter="20" class="rate-section">
        <el-col :span="6">
          <div class="rate-card">
            <h3 class="card-title">整改完成率</h3>
            <div class="rate-display">
              <el-progress
                type="dashboard"
                :percentage="rectifyRate"
                :color="rectifyRateColor"
                :width="180"
              >
                <template #default="{ percentage }">
                  <span class="rate-value">{{ percentage }}%</span>
                  <span class="rate-label">整改完成率</span>
                </template>
              </el-progress>
            </div>
          </div>
        </el-col>

        <el-col :span="18">
          <div class="chart-card">
            <h3 class="card-title">7天趋势分析</h3>
            <div ref="trendChartRef" class="chart-container"></div>
            <div v-if="!hasTrendData" class="chart-empty">
              <el-icon :size="48"><DataLine /></el-icon>
              <span>暂无趋势数据</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 厂区和类型统计 -->
      <el-row :gutter="20" class="chart-section">
        <el-col :span="12">
          <div class="chart-card">
            <h3 class="card-title">按厂区统计</h3>
            <div ref="factoryChartRef" class="chart-container"></div>
            <div v-if="!hasFactoryData" class="chart-empty">
              <el-icon :size="48"><OfficeBuilding /></el-icon>
              <span>暂无厂区数据</span>
            </div>
          </div>
        </el-col>

        <el-col :span="12">
          <div class="chart-card">
            <h3 class="card-title">按隐患类型统计</h3>
            <div ref="typeChartRef" class="chart-container"></div>
            <div v-if="!hasTypeData" class="chart-empty">
              <el-icon :size="48"><Collection /></el-icon>
              <span>暂无类型数据</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 严重度和闭环时长统计 -->
      <el-row :gutter="20" class="chart-section">
        <el-col :span="12">
          <div class="chart-card">
            <h3 class="card-title">按严重度统计</h3>
            <div ref="severityChartRef" class="chart-container"></div>
            <div v-if="!hasSeverityData" class="chart-empty">
              <el-icon :size="48"><WarningFilled /></el-icon>
              <span>暂无严重度数据</span>
            </div>
          </div>
        </el-col>

        <el-col :span="12">
          <div class="chart-card">
            <h3 class="card-title">闭环时长统计</h3>
            <div ref="durationChartRef" class="chart-container"></div>
            <div v-if="!hasDurationData" class="chart-empty">
              <el-icon :size="48"><Timer /></el-icon>
              <span>暂无闭环时长数据</span>
            </div>
            <div v-else class="duration-summary">
              <div class="summary-item">
                <span class="summary-label">平均闭环时长</span>
                <span class="summary-value">{{ stats.closeDuration?.avgDuration || 0 }} 小时</span>
              </div>
              <div class="summary-item">
                <span class="summary-label">24小时内闭环</span>
                <span class="summary-value success">{{ stats.closeDuration?.within24h || 0 }} 件</span>
              </div>
              <div class="summary-item">
                <span class="summary-label">72小时内闭环</span>
                <span class="summary-value info">{{ stats.closeDuration?.within72h || 0 }} 件</span>
              </div>
              <div class="summary-item">
                <span class="summary-label">超过72小时</span>
                <span class="summary-value warning">{{ stats.closeDuration?.over72h || 0 }} 件</span>
              </div>
            </div>
          </div>
        </el-col>
      </el-row>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getDashboardStatistics, getShutdownStatistics } from '@/api/hazard'
import dayjs from 'dayjs'

// 加载状态
const loading = ref(false)

// 当前时间
const currentTime = ref(dayjs().format('YYYY-MM-DD HH:mm:ss'))

// 统计数据
const stats = ref({
  basic: {},
  factoryAreaList: [],
  hazardTypeList: [],
  severityList: [],
  closeDuration: {},
  trendList: []
})

const shutdownStats = ref([])

// 图表引用
const trendChartRef = ref(null)
const factoryChartRef = ref(null)
const typeChartRef = ref(null)
const severityChartRef = ref(null)
const durationChartRef = ref(null)

let trendChart = null
let factoryChart = null
let typeChart = null
let severityChart = null
let durationChart = null

// 判断是否为空
const isEmpty = computed(() => {
  const total = stats.value.basic?.total || 0
  return total === 0
})

// 判断各图表是否有数据
const hasTrendData = computed(() => {
  return (stats.value.trendList || []).length > 0
})

const hasFactoryData = computed(() => {
  const list = stats.value.factoryAreaList || []
  return list.length > 0 && list.some(item => item.total > 0)
})

const hasTypeData = computed(() => {
  const list = stats.value.hazardTypeList || []
  return list.length > 0 && list.some(item => item.count > 0)
})

const hasSeverityData = computed(() => {
  const list = stats.value.severityList || []
  return list.length > 0 && list.some(item => item.count > 0)
})

const hasDurationData = computed(() => {
  const duration = stats.value.closeDuration
  if (!duration) return false
  return (duration.within24h || 0) + (duration.within72h || 0) + (duration.over72h || 0) > 0
})

// 整改率
const rectifyRate = computed(() => {
  return stats.value.basic?.rectifyRate ? Number(stats.value.basic.rectifyRate.toFixed(1)) : 0
})

// 整改率颜色
const rectifyRateColor = computed(() => {
  const rate = rectifyRate.value
  if (rate >= 80) return '#52C41A'
  if (rate >= 60) return '#1890FF'
  if (rate >= 40) return '#FAAD14'
  return '#FF4D4F'
})

// 加载数据
async function loadData() {
  loading.value = true
  try {
    const [data, shutdownData] = await Promise.all([
      getDashboardStatistics(),
      getShutdownStatistics()
    ])
    stats.value = data
    shutdownStats.value = shutdownData || []
    console.log('统计大屏数据:', data)

    renderTrendChart()
    renderFactoryChart()
    renderTypeChart()
    renderSeverityChart()
    renderDurationChart()

    currentTime.value = dayjs().format('YYYY-MM-DD HH:mm:ss')
  } catch (error) {
    console.error('加载统计数据失败:', error)
  } finally {
    loading.value = false
  }
}

// 渲染空状态图表
function renderEmptyChart(chart) {
  if (!chart) return
  chart.setOption({
    title: {
      text: '暂无数据',
      left: 'center',
      top: 'center',
      textStyle: {
        color: '#999',
        fontSize: 16,
        fontWeight: 'normal'
      }
    }
  })
}

// 渲染趋势图
function renderTrendChart() {
  if (!trendChartRef.value) return

  if (!trendChart) {
    trendChart = echarts.init(trendChartRef.value)
  }

  const trendList = stats.value.trendList || []

  if (trendList.length === 0) {
    renderEmptyChart(trendChart)
    return
  }

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'cross' }
    },
    legend: {
      data: ['新增隐患', '闭环隐患'],
      top: 0
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '15%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trendList.map(item => item.date)
    },
    yAxis: {
      type: 'value'
    },
    series: [
      {
        name: '新增隐患',
        type: 'line',
        smooth: true,
        data: trendList.map(item => item.newCount),
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(24, 144, 255, 0.3)' },
            { offset: 1, color: 'rgba(24, 144, 255, 0.05)' }
          ])
        },
        lineStyle: { color: '#1890FF', width: 2 },
        itemStyle: { color: '#1890FF' }
      },
      {
        name: '闭环隐患',
        type: 'line',
        smooth: true,
        data: trendList.map(item => item.closedCount),
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(82, 196, 26, 0.3)' },
            { offset: 1, color: 'rgba(82, 196, 26, 0.05)' }
          ])
        },
        lineStyle: { color: '#52C41A', width: 2 },
        itemStyle: { color: '#52C41A' }
      }
    ]
  }

  trendChart.setOption(option)
}

// 渲染厂区统计图
function renderFactoryChart() {
  if (!factoryChartRef.value) return

  if (!factoryChart) {
    factoryChart = echarts.init(factoryChartRef.value)
  }

  const factoryList = stats.value.factoryAreaList || []

  if (factoryList.length === 0 || !factoryList.some(item => item.total > 0)) {
    renderEmptyChart(factoryChart)
    return
  }

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' }
    },
    legend: {
      data: ['待处理', '处理中', '已闭环'],
      top: 0
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '15%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: factoryList.map(item => item.factoryArea)
    },
    yAxis: {
      type: 'value'
    },
    series: [
      {
        name: '待处理',
        type: 'bar',
        stack: 'total',
        data: factoryList.map(item => item.pending),
        itemStyle: { color: '#FAAD14' }
      },
      {
        name: '处理中',
        type: 'bar',
        stack: 'total',
        data: factoryList.map(item => item.processing),
        itemStyle: { color: '#1890FF' }
      },
      {
        name: '已闭环',
        type: 'bar',
        stack: 'total',
        data: factoryList.map(item => item.closed),
        itemStyle: { color: '#52C41A' }
      }
    ]
  }

  factoryChart.setOption(option)
}

// 渲染类型统计图
function renderTypeChart() {
  if (!typeChartRef.value) return

  if (!typeChart) {
    typeChart = echarts.init(typeChartRef.value)
  }

  const typeList = stats.value.hazardTypeList || []

  if (typeList.length === 0 || !typeList.some(item => item.count > 0)) {
    renderEmptyChart(typeChart)
    return
  }

  const data = typeList.map(item => ({
    name: item.hazardType,
    value: item.count
  })).filter(item => item.value > 0)

  const option = {
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c} ({d}%)'
    },
    legend: {
      orient: 'vertical',
      left: 'left',
      top: 'center'
    },
    series: [
      {
        name: '隐患类型',
        type: 'pie',
        radius: ['40%', '70%'],
        center: ['65%', '50%'],
        avoidLabelOverlap: false,
        itemStyle: {
          borderRadius: 10,
          borderColor: '#fff',
          borderWidth: 2
        },
        label: {
          show: false
        },
        emphasis: {
          label: {
            show: true,
            fontSize: 14,
            fontWeight: 'bold'
          }
        },
        data: data,
        color: ['#1890FF', '#52C41A', '#FAAD14', '#722ED1', '#13C2C2', '#EB2F96', '#FA8C16', '#2F54EB']
      }
    ]
  }

  typeChart.setOption(option)
}

// 渲染严重度统计图
function renderSeverityChart() {
  if (!severityChartRef.value) return

  if (!severityChart) {
    severityChart = echarts.init(severityChartRef.value)
  }

  const severityList = stats.value.severityList || []

  if (severityList.length === 0 || !severityList.some(item => item.count > 0)) {
    renderEmptyChart(severityChart)
    return
  }

  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' }
    },
    legend: {
      data: ['总数', '待处理', '已闭环'],
      top: 0
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '15%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: severityList.map(item => item.severityName)
    },
    yAxis: {
      type: 'value'
    },
    series: [
      {
        name: '总数',
        type: 'bar',
        data: severityList.map(item => item.count),
        itemStyle: { color: '#722ED1' }
      },
      {
        name: '待处理',
        type: 'bar',
        data: severityList.map(item => item.pending),
        itemStyle: { color: '#FAAD14' }
      },
      {
        name: '已闭环',
        type: 'bar',
        data: severityList.map(item => item.closed),
        itemStyle: { color: '#52C41A' }
      }
    ]
  }

  severityChart.setOption(option)
}

// 渲染闭环时长统计图
function renderDurationChart() {
  if (!durationChartRef.value) return

  if (!durationChart) {
    durationChart = echarts.init(durationChartRef.value)
  }

  const ranges = stats.value.closeDuration?.ranges || []

  if (ranges.length === 0 || !ranges.some(item => item.count > 0)) {
    renderEmptyChart(durationChart)
    return
  }

  const data = ranges.map(item => ({
    name: item.range,
    value: item.count
  }))

  const option = {
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c}件 ({d}%)'
    },
    series: [
      {
        name: '闭环时长',
        type: 'pie',
        radius: ['30%', '60%'],
        center: ['50%', '50%'],
        data: data,
        color: ['#52C41A', '#1890FF', '#FAAD14'],
        label: {
          show: true,
          formatter: '{b}\n{d}%'
        },
        emphasis: {
          label: {
            show: true,
            fontSize: 14,
            fontWeight: 'bold'
          }
        }
      }
    ]
  }

  durationChart.setOption(option)
}

// 监听窗口大小变化
function handleResize() {
  trendChart?.resize()
  factoryChart?.resize()
  typeChart?.resize()
  severityChart?.resize()
  durationChart?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  factoryChart?.dispose()
  typeChart?.dispose()
  severityChart?.dispose()
  durationChart?.dispose()
})
</script>

<style lang="scss" scoped>
.statistics-page {
  padding: 20px;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e8ec 100%);
  min-height: calc(100vh - 60px);
}

// 全局空状态
.empty-state {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 400px;
  background: #fff;
  border-radius: 12px;
  margin-top: 20px;
}

// 顶部标题栏
.header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  padding: 16px 24px;
  background: linear-gradient(90deg, #1890FF 0%, #722ED1 100%);
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(24, 144, 255, 0.3);

  .page-title {
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 0;
    font-size: 24px;
    font-weight: 600;
    color: #fff;
  }

  .header-info {
    display: flex;
    align-items: center;
    gap: 16px;

    .update-time {
      color: rgba(255, 255, 255, 0.85);
      font-size: 14px;
    }
  }
}

// 统计卡片
.stat-cards {
  margin-bottom: 20px;

  .stat-card {
    display: flex;
    flex-direction: column;
    padding: 24px;
    background: #fff;
    border-radius: 12px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
    transition: transform 0.3s, box-shadow 0.3s;

    &:hover {
      transform: translateY(-4px);
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
    }

    .stat-icon {
      width: 64px;
      height: 64px;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 16px;
      margin-bottom: 16px;
    }

    .stat-info {
      .stat-value {
        font-size: 36px;
        font-weight: 700;
        color: #333;
        line-height: 1;
      }

      .stat-label {
        font-size: 14px;
        color: #999;
        margin-top: 8px;
      }
    }

    .stat-trend {
      margin-top: 12px;
      padding-top: 12px;
      border-top: 1px solid #f0f0f0;

      .trend-up {
        color: #52C41A;
        font-size: 13px;
      }

      .trend-warning {
        color: #FAAD14;
        font-size: 13px;
      }

      .trend-info {
        color: #1890FF;
        font-size: 13px;
      }
    }

    &.total .stat-icon {
      background: linear-gradient(135deg, rgba(24, 144, 255, 0.15) 0%, rgba(24, 144, 255, 0.05) 100%);
      color: #1890FF;
    }

    &.pending .stat-icon {
      background: linear-gradient(135deg, rgba(250, 173, 20, 0.15) 0%, rgba(250, 173, 20, 0.05) 100%);
      color: #FAAD14;
    }

    &.processing .stat-icon {
      background: linear-gradient(135deg, rgba(114, 46, 209, 0.15) 0%, rgba(114, 46, 209, 0.05) 100%);
      color: #722ED1;
    }

    &.closed .stat-icon {
      background: linear-gradient(135deg, rgba(82, 196, 26, 0.15) 0%, rgba(82, 196, 26, 0.05) 100%);
      color: #52C41A;
    }
  }
}

// 整改率区域
.rate-section {
  margin-bottom: 20px;

  .rate-card {
    background: #fff;
    border-radius: 12px;
    padding: 24px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
    height: 100%;

    .card-title {
      font-size: 16px;
      font-weight: 600;
      color: #333;
      margin-bottom: 20px;
    }

    .rate-display {
      display: flex;
      justify-content: center;
      align-items: center;

      .rate-value {
        display: block;
        font-size: 32px;
        font-weight: 700;
        color: #333;
      }

      .rate-label {
        display: block;
        font-size: 14px;
        color: #999;
        margin-top: 8px;
      }
    }
  }
}

// 图表卡片
.chart-section {
  margin-bottom: 20px;
}

.chart-card {
  background: #fff;
  border-radius: 12px;
  padding: 24px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
  position: relative;

  .card-title {
    font-size: 16px;
    font-weight: 600;
    color: #333;
    margin-bottom: 20px;
    padding-bottom: 12px;
    border-bottom: 2px solid #f0f0f0;
  }
}

// 图表容器
.chart-container {
  height: 300px;
  position: relative;
}

// 图表空状态
.chart-empty {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  color: #999;
  font-size: 14px;

  .el-icon {
    color: #d9d9d9;
  }
}

// 闭环时长摘要
.duration-summary {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #f0f0f0;

  .summary-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 12px;
    background: #fafafa;
    border-radius: 8px;

    .summary-label {
      font-size: 13px;
      color: #666;
    }

    .summary-value {
      font-size: 15px;
      font-weight: 600;
      color: #333;

      &.success {
        color: #52C41A;
      }

      &.info {
        color: #1890FF;
      }

      &.warning {
        color: #FAAD14;
      }
    }
  }
}

.shutdown-section {
  margin-bottom: 20px;

  .section-title {
    font-size: 20px;
    font-weight: 600;
    color: #333;
    margin: 0 0 16px 0;
    padding-left: 12px;
    border-left: 4px solid #FF4D4F;
  }

  .card {
    background: #fff;
    border-radius: 12px;
    padding: 20px;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
  }
}

.text-muted {
  color: #999;
  font-size: 12px;
}
</style>
