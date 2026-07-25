<template>
  <!-- 数据概览页面 -->
  <div class="page-container">
    <!-- 统计卡片 -->
    <el-row :gutter="20" class="stat-cards">
      <el-col :span="6">
        <div class="stat-card total">
          <div class="stat-icon">
            <el-icon :size="32"><Warning /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.total || 0 }}</div>
            <div class="stat-label">隐患总数</div>
          </div>
        </div>
      </el-col>
      
      <el-col :span="6">
        <div class="stat-card pending">
          <div class="stat-icon">
            <el-icon :size="32"><Clock /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.pending || 0 }}</div>
            <div class="stat-label">待处理</div>
          </div>
        </div>
      </el-col>
      
      <el-col :span="6">
        <div class="stat-card processing">
          <div class="stat-icon">
            <el-icon :size="32"><Loading /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.processing || 0 }}</div>
            <div class="stat-label">处理中</div>
          </div>
        </div>
      </el-col>
      
      <el-col :span="6">
        <div class="stat-card closed">
          <div class="stat-icon">
            <el-icon :size="32"><CircleCheck /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats.closed || 0 }}</div>
            <div class="stat-label">已闭环</div>
          </div>
        </div>
      </el-col>
    </el-row>
    
    <!-- 图表区域 -->
    <el-row :gutter="20">
      <el-col :span="12">
        <div class="card">
          <h3 class="card-title">状态分布</h3>
          <div ref="pieChartRef" class="chart-container"></div>
        </div>
      </el-col>
      
      <el-col :span="12">
        <div class="card">
          <h3 class="card-title">整改率</h3>
          <div class="rate-container">
            <el-progress
              type="dashboard"
              :percentage="rectifyRate"
              :color="rectifyRateColor"
              :width="200"
            >
              <template #default="{ percentage }">
                <span class="rate-value">{{ percentage }}%</span>
                <span class="rate-label">整改完成率</span>
              </template>
            </el-progress>
            <div class="rate-info">
              <div class="rate-item">
                <span class="label">已推送</span>
                <span class="value">{{ stats.pushed || 0 }}</span>
              </div>
              <div class="rate-item">
                <span class="label">整改中</span>
                <span class="value">{{ stats.rectifying || 0 }}</span>
              </div>
              <div class="rate-item">
                <span class="label">待复查</span>
                <span class="value">{{ stats.reviewing || 0 }}</span>
              </div>
              <div class="rate-item">
                <span class="label">待验收</span>
                <span class="value">{{ stats.accepting || 0 }}</span>
              </div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getStatistics } from '@/api/hazard'

// 统计数据
const stats = ref({})

// 图表引用
const pieChartRef = ref(null)
let pieChart = null

// 整改率
const rectifyRate = computed(() => {
  return stats.value.rectifyRate ? Number(stats.value.rectifyRate.toFixed(1)) : 0
})

// 整改率颜色
const rectifyRateColor = computed(() => {
  const rate = rectifyRate.value
  if (rate >= 80) return '#52C41A'
  if (rate >= 60) return '#1890FF'
  if (rate >= 40) return '#FAAD14'
  return '#FF4D4F'
})

// 加载统计数据
async function loadStats() {
  try {
    stats.value = await getStatistics()
    console.log('统计数据:', stats.value)
    renderPieChart()
  } catch (error) {
    console.error('加载统计数据失败:', error)
  }
}

// 渲染饼图
function renderPieChart() {
  if (!pieChartRef.value) return
  
  if (!pieChart) {
    pieChart = echarts.init(pieChartRef.value)
  }
  
  // 从统计数据构建状态分布
  const data = [
    { name: '待处理', value: stats.value.pending || 0 },
    { name: '已推送', value: stats.value.pushed || 0 },
    { name: '整改中', value: stats.value.rectifying || 0 },
    { name: '待复查', value: stats.value.reviewing || 0 },
    { name: '待验收', value: stats.value.accepting || 0 },
    { name: '已闭环', value: stats.value.closed || 0 }
  ].filter(item => item.value > 0) // 过滤掉值为0的项
  
  if (data.length === 0) {
    // 没有数据时显示提示
    pieChart.setOption({
      title: {
        text: '暂无数据',
        left: 'center',
        top: 'center',
        textStyle: {
          color: '#999',
          fontSize: 16
        }
      }
    })
    return
  }
  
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
        name: '隐患状态',
        type: 'pie',
        radius: ['40%', '70%'],
        center: ['60%', '50%'],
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
        color: ['#FAAD14', '#1890FF', '#722ED1', '#13C2C2', '#2F54EB', '#52C41A']
      }
    ]
  }
  
  pieChart.setOption(option)
}

// 监听窗口大小变化
function handleResize() {
  pieChart?.resize()
}

onMounted(() => {
  loadStats()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  pieChart?.dispose()
})
</script>

<style lang="scss" scoped>
// 统计卡片
.stat-cards {
  margin-bottom: 20px;
  
  .stat-card {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 24px;
    background: #fff;
    border-radius: 8px;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
    
    .stat-icon {
      width: 64px;
      height: 64px;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 12px;
    }
    
    .stat-info {
      .stat-value {
        font-size: 28px;
        font-weight: 600;
        color: #333;
      }
      
      .stat-label {
        font-size: 14px;
        color: #999;
        margin-top: 4px;
      }
    }
    
    &.total .stat-icon {
      background: rgba(24, 144, 255, 0.1);
      color: #1890FF;
    }
    
    &.pending .stat-icon {
      background: rgba(250, 173, 20, 0.1);
      color: #FAAD14;
    }
    
    &.processing .stat-icon {
      background: rgba(114, 46, 209, 0.1);
      color: #722ED1;
    }
    
    &.closed .stat-icon {
      background: rgba(82, 196, 26, 0.1);
      color: #52C41A;
    }
  }
}

// 卡片
.card {
  background: #fff;
  border-radius: 8px;
  padding: 20px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  
  .card-title {
    font-size: 16px;
    font-weight: 600;
    color: #333;
    margin-bottom: 20px;
  }
}

// 图表容器
.chart-container {
  height: 300px;
}

// 整改率容器
.rate-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 20px 0;
  
  .rate-value {
    display: block;
    font-size: 32px;
    font-weight: 600;
    color: #333;
  }
  
  .rate-label {
    display: block;
    font-size: 14px;
    color: #999;
    margin-top: 8px;
  }
  
  .rate-info {
    display: flex;
    gap: 40px;
    margin-top: 20px;
    
    .rate-item {
      text-align: center;
      
      .label {
        display: block;
        font-size: 14px;
        color: #999;
      }
      
      .value {
        display: block;
        font-size: 24px;
        font-weight: 600;
        color: #333;
        margin-top: 8px;
      }
    }
  }
}
</style>
