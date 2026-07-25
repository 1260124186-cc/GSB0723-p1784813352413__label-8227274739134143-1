<template>
  <!-- 隐患详情页面 -->
  <div class="page-container">
    <!-- 返回按钮 -->
    <div class="page-header">
      <el-button @click="$router.back()">
        <el-icon><ArrowLeft /></el-icon>
        返回
      </el-button>
    </div>

    <div v-loading="loading" class="detail-container">
      <!-- 高风险/重点跟踪 状态提示 -->
      <el-alert
        v-if="detail.riskLevel === 1 || detail.keyTrack === 1 || detail.overdue"
        :title="headerAlertText"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />

      <!-- 基本信息卡片 -->
      <div class="card">
        <h3 class="card-title">基本信息</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="隐患编号">{{ detail.hazardNo }}</el-descriptions-item>
          <el-descriptions-item label="上报人">{{ detail.reporterName }}</el-descriptions-item>
          <el-descriptions-item label="上报时间">{{ formatDate(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <span :class="['status-tag', getStatusClass(detail.status)]">
              {{ getStatusText(detail.status) }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="当前层级">{{ detail.currentLevel }}级</el-descriptions-item>
          <el-descriptions-item label="当前处理人">{{ detail.assigneeName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="隐患描述" :span="3">{{ detail.description }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 停工窗口信息 -->
      <div v-if="detail.shutdownWindowId" class="card">
        <h3 class="card-title">停工窗口信息</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="窗口编号">{{ detail.windowNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="区域等级">{{ detail.areaLevelName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="检查点位">{{ detail.checkPoint || '-' }}</el-descriptions-item>
          <el-descriptions-item label="隐患分类">{{ detail.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="风险等级">
            <el-tag :type="detail.riskLevel === 1 ? 'danger' : 'info'">{{ detail.riskLevelName || '普通' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="重点跟踪">
            <el-tag v-if="detail.keyTrack === 1" type="warning">是</el-tag>
            <span v-else>否</span>
          </el-descriptions-item>
          <el-descriptions-item label="整改时限">{{ formatDate(detail.deadlineTime) }}</el-descriptions-item>
          <el-descriptions-item label="是否逾期">
            <el-tag v-if="detail.overdue" type="danger" effect="dark">已逾期 {{ detail.overdueDuration }} 小时</el-tag>
            <span v-else>未逾期</span>
          </el-descriptions-item>
          <el-descriptions-item label="最近复核结论">{{ detail.latestRecheckResult || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 跟进记录列表 -->
      <div v-if="detail.follows?.length" class="card">
        <h3 class="card-title">跟进记录（{{ detail.follows.length }} 条）</h3>
        <el-table :data="detail.follows" stripe>
          <el-table-column prop="reporterName" label="上报人" width="120" />
          <el-table-column label="上报时间" width="180">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
          <el-table-column prop="description" label="补充描述" show-overflow-tooltip />
          <el-table-column label="现场照片" width="120">
            <template #default="{ row }">
              <el-image
                v-if="row.images && row.images.length"
                :src="row.images[0].imageUrl"
                :preview-src-list="row.images.map(i => i.imageUrl)"
                fit="cover"
                style="width: 50px; height: 50px; border-radius: 4px"
              />
              <span v-else class="no-image">无</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 上报图片 -->
      <div class="card">
        <h3 class="card-title">上报图片</h3>
        <div class="image-list">
          <el-image
            v-for="(img, index) in reportImages"
            :key="index"
            :src="img.imageUrl"
            :preview-src-list="reportImages.map(i => i.imageUrl)"
            :initial-index="index"
            fit="cover"
            class="image-item"
          />
          <div v-if="!reportImages.length" class="no-image">暂无图片</div>
        </div>
      </div>

      <!-- AI分析结果 -->
      <div v-if="detail.aiAnalysis" class="card">
        <h3 class="card-title">AI分析结果</h3>
        <div v-if="parsedAiAnalysis && parsedAiAnalysis.hasHazard" class="ai-result-content">
          <div class="ai-severity">
            <span class="label">风险等级：</span>
            <span :class="['severity-tag', parsedAiAnalysis.severity]">{{ getSeverityText(parsedAiAnalysis.severity) }}</span>
          </div>
          <div v-if="parsedAiAnalysis.hazards && parsedAiAnalysis.hazards.length" class="ai-hazards">
            <div v-for="(hazard, index) in parsedAiAnalysis.hazards" :key="index" class="hazard-item">
              <div class="hazard-header">
                <span class="hazard-index">{{ index + 1 }}</span>
                <span class="hazard-title">{{ hazard.title || '安全隐患' }}</span>
              </div>
              <div v-if="hazard.description" class="hazard-desc">{{ hazard.description }}</div>
              <div v-if="hazard.suggestion" class="hazard-suggestion">
                <span class="suggestion-label">整改建议：</span>{{ hazard.suggestion }}
              </div>
            </div>
          </div>
          <div v-else class="ai-no-detail">
            <p>检测到安全隐患，风险等级：{{ getSeverityText(parsedAiAnalysis.severity) }}</p>
          </div>
        </div>
        <div v-else-if="parsedAiAnalysis && !parsedAiAnalysis.hasHazard" class="ai-safe">
          <el-icon class="safe-icon"><CircleCheck /></el-icon>
          <span>未检测到明显安全隐患</span>
        </div>
        <div v-else class="ai-raw">
          <pre class="ai-result">{{ formatAiAnalysisText(detail.aiAnalysis) }}</pre>
        </div>
      </div>

      <!-- 关联法规 -->
      <div v-if="detail.regulations?.length" class="card">
        <h3 class="card-title">违反法规</h3>
        <el-table :data="detail.regulations" stripe>
          <el-table-column prop="code" label="编号" width="120" />
          <el-table-column prop="title" label="标题" width="200" />
          <el-table-column prop="content" label="内容" show-overflow-tooltip />
          <el-table-column prop="category" label="分类" width="120" />
        </el-table>
      </div>

      <!-- 整改信息 -->
      <div v-if="detail.rectifyDesc" class="card">
        <h3 class="card-title">整改信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="整改人">{{ detail.rectifyUserName }}</el-descriptions-item>
          <el-descriptions-item label="整改时间">{{ formatDate(detail.rectifyTime) }}</el-descriptions-item>
          <el-descriptions-item label="整改说明" :span="2">{{ detail.rectifyDesc }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="sub-title">整改后图片</h4>
        <div class="image-list">
          <el-image
            v-for="(img, index) in rectifyImages"
            :key="index"
            :src="img.imageUrl"
            :preview-src-list="rectifyImages.map(i => i.imageUrl)"
            :initial-index="index"
            fit="cover"
            class="image-item"
          />
          <div v-if="!rectifyImages.length" class="no-image">暂无图片</div>
        </div>

        <!-- 停工窗口整改前后对比 -->
        <template v-if="beforeImages.length || afterImages.length">
          <h4 class="sub-title">整改前照片</h4>
          <div class="image-list">
            <el-image
              v-for="(img, index) in beforeImages"
              :key="'b' + index"
              :src="img.imageUrl"
              :preview-src-list="beforeImages.map(i => i.imageUrl)"
              :initial-index="index"
              fit="cover"
              class="image-item"
            />
            <div v-if="!beforeImages.length" class="no-image">暂无图片</div>
          </div>
          <h4 class="sub-title">整改后照片（对比）</h4>
          <div class="image-list">
            <el-image
              v-for="(img, index) in afterImages"
              :key="'a' + index"
              :src="img.imageUrl"
              :preview-src-list="afterImages.map(i => i.imageUrl)"
              :initial-index="index"
              fit="cover"
              class="image-item"
            />
            <div v-if="!afterImages.length" class="no-image">暂无图片</div>
          </div>
        </template>
      </div>

      <!-- 复查/验收信息 -->
      <div v-if="detail.reviewUserId" class="card">
        <h3 class="card-title">复查/验收信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="复查人">{{ detail.reviewUserName }}</el-descriptions-item>
          <el-descriptions-item label="复查时间">{{ formatDate(detail.reviewTime) }}</el-descriptions-item>
          <el-descriptions-item label="复查结果">
            <el-tag :type="detail.reviewResult === 1 ? 'success' : 'danger'">
              {{ detail.reviewResult === 1 ? '通过' : '不通过' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="复查备注">{{ detail.reviewRemark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div v-if="detail.acceptUserId" class="card">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="验收人">{{ detail.acceptUserName }}</el-descriptions-item>
          <el-descriptions-item label="验收时间">{{ formatDate(detail.acceptTime) }}</el-descriptions-item>
          <el-descriptions-item label="验收结果">
            <el-tag :type="detail.acceptResult === 1 ? 'success' : 'danger'">
              {{ detail.acceptResult === 1 ? '通过' : '不通过' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="验收备注">{{ detail.acceptRemark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 操作日志 -->
      <div v-if="detail.logs?.length" class="card">
        <h3 class="card-title">操作日志</h3>
        <el-timeline>
          <el-timeline-item
            v-for="log in detail.logs"
            :key="log.id"
            :timestamp="formatDate(log.createTime)"
            placement="top"
          >
            <div class="log-content">
              <span class="log-user">{{ log.userName }}</span>
              <span class="log-action">{{ log.content }}</span>
              <span v-if="log.remark" class="log-remark">{{ log.remark }}</span>
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getHazardDetail } from '@/api/hazard'
import dayjs from 'dayjs'

const route = useRoute()

// 加载状态
const loading = ref(false)

// 详情数据
const detail = ref({})

// 上报图片（type=1）
const reportImages = computed(() => {
  return (detail.value.images || []).filter(img => img.type === 1)
})

// 整改图片（type=2）
const rectifyImages = computed(() => {
  return (detail.value.images || []).filter(img => img.type === 2)
})

// 整改前图片（type=3）
const beforeImages = computed(() => {
  return (detail.value.images || []).filter(img => img.type === 3)
})

// 整改后对比图片（type=4）
const afterImages = computed(() => {
  return (detail.value.images || []).filter(img => img.type === 4)
})

// 头部提示文本
const headerAlertText = computed(() => {
  const parts = []
  if (detail.value.riskLevel === 1) parts.push('高风险')
  if (detail.value.keyTrack === 1) parts.push('重点跟踪')
  if (detail.value.overdue) parts.push(`已逾期${detail.value.overdueDuration || 0}小时`)
  return `该隐患为：${parts.join(' / ')}，请重点关注并及时处理`
})

// 解析后的AI分析结果
const parsedAiAnalysis = computed(() => {
  if (!detail.value.aiAnalysis) return null
  try {
    let result = detail.value.aiAnalysis
    // 如果是字符串，尝试解析
    if (typeof result === 'string') {
      // 尝试提取JSON部分
      const jsonMatch = result.match(/\{[\s\S]*\}/)
      if (jsonMatch) {
        result = JSON.parse(jsonMatch[0])
      } else {
        result = JSON.parse(result)
      }
    }

    console.log('解析后的AI分析结果:', result)

    // 确保hazards是数组
    const hazards = Array.isArray(result.hazards) ? result.hazards : []

    // 确保返回的对象有必要的字段
    return {
      hasHazard: result.hasHazard === true || hazards.length > 0,
      severity: result.severity || (hazards.length > 0 ? 'medium' : 'safe'),
      hazards: hazards,
      regulations: result.regulations || []
    }
  } catch (e) {
    console.error('解析AI分析结果失败:', e)
    return null
  }
})

// 格式化AI分析结果为用户友好的文本
function formatAiAnalysisText(json) {
  try {
    let result = json
    if (typeof result === 'string') {
      const jsonMatch = result.match(/\{[\s\S]*\}/)
      if (jsonMatch) {
        result = JSON.parse(jsonMatch[0])
      } else {
        result = JSON.parse(result)
      }
    }

    let text = ''

    if (result.hasHazard) {
      text += `【风险等级】${getSeverityText(result.severity)}\n\n`

      if (result.hazards && result.hazards.length > 0) {
        text += '【检测到的隐患】\n'
        result.hazards.forEach((h, i) => {
          text += `${i + 1}. ${h.title || '安全隐患'}\n`
          if (h.description) text += `   描述：${h.description}\n`
          if (h.suggestion) text += `   建议：${h.suggestion}\n`
          text += '\n'
        })
      }

      if (result.regulations && result.regulations.length > 0) {
        text += '【可能违反的法规】\n'
        result.regulations.forEach((r, i) => {
          text += `${i + 1}. ${r}\n`
        })
      }
    } else {
      text = '未检测到明显安全隐患'
    }

    return text.trim()
  } catch {
    return json
  }
}

// 加载详情
async function loadDetail() {
  loading.value = true

  try {
    const id = route.params.id
    detail.value = await getHazardDetail(id)
  } catch (error) {
    console.error('加载详情失败:', error)
  } finally {
    loading.value = false
  }
}

// 获取状态文本
function getStatusText(status) {
  const map = {
    0: '待处理',
    1: '已推送',
    2: '整改中',
    3: '待复查',
    4: '待验收',
    5: '已闭环',
    6: '已驳回',
    7: '待复核'
  }
  return map[status] || '未知'
}

// 获取状态样式类
function getStatusClass(status) {
  const map = {
    0: 'status-pending',
    1: 'status-pushed',
    2: 'status-rectifying',
    3: 'status-reviewing',
    4: 'status-accepting',
    5: 'status-closed',
    6: 'status-rejected',
    7: 'status-rechecking'
  }
  return map[status] || ''
}

// 获取严重程度文本
function getSeverityText(severity) {
  const map = {
    'high': '高危',
    'medium': '中危',
    'low': '低危',
    'safe': '安全'
  }
  return map[severity] || '未知'
}

// 格式化日期
function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => {
  loadDetail()
})
</script>

<style lang="scss" scoped>
.detail-container {
  .card {
    margin-bottom: 20px;

    .card-title {
      font-size: 16px;
      font-weight: 600;
      color: #333;
      margin-bottom: 16px;
      padding-bottom: 12px;
      border-bottom: 1px solid #eee;
    }

    .sub-title {
      font-size: 14px;
      font-weight: 500;
      color: #666;
      margin: 16px 0 12px;
    }
  }

  .image-list {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;

    .image-item {
      width: 120px;
      height: 120px;
      border-radius: 8px;
      cursor: pointer;
    }

    .no-image {
      color: #999;
      font-size: 14px;
    }
  }

  // 状态标签
  .status-tag {
    display: inline-block;
    padding: 4px 12px;
    border-radius: 12px;
    font-size: 12px;
    font-weight: 500;
  }

  .status-pending {
    background: #FFF7E6;
    color: #D46B08;
  }

  .status-pushed {
    background: #E6F7FF;
    color: #1890FF;
  }

  .status-rectifying {
    background: #F9F0FF;
    color: #722ED1;
  }

  .status-reviewing {
    background: #E6FFFB;
    color: #13C2C2;
  }

  .status-accepting {
    background: #FFFBE6;
    color: #D48806;
  }

  .status-closed {
    background: #F6FFED;
    color: #52C41A;
  }

  .status-rejected {
    background: #FFF1F0;
    color: #FF4D4F;
  }

  // AI分析结果样式
  .ai-result-content {
    .ai-severity {
      margin-bottom: 16px;

      .label {
        color: #666;
        margin-right: 8px;
      }

      .severity-tag {
        display: inline-block;
        padding: 4px 12px;
        border-radius: 12px;
        font-size: 12px;
        font-weight: 500;

        &.high {
          background: #FFF1F0;
          color: #FF4D4F;
        }

        &.medium {
          background: #FFF7E6;
          color: #FA8C16;
        }

        &.low {
          background: #FFFBE6;
          color: #D48806;
        }

        &.safe {
          background: #F6FFED;
          color: #52C41A;
        }
      }
    }

    .ai-hazards {
      .hazard-item {
        background: #F9F0FF;
        border-radius: 8px;
        padding: 16px;
        margin-bottom: 12px;
        border-left: 4px solid #722ED1;

        &:last-child {
          margin-bottom: 0;
        }

        .hazard-header {
          display: flex;
          align-items: center;
          margin-bottom: 8px;

          .hazard-index {
            width: 24px;
            height: 24px;
            background: #722ED1;
            color: #fff;
            border-radius: 50%;
            display: flex;
            align-items: center;
            justify-content: center;
            font-size: 12px;
            margin-right: 8px;
          }

          .hazard-title {
            font-weight: 600;
            color: #333;
          }
        }

        .hazard-desc {
          color: #666;
          font-size: 14px;
          line-height: 1.6;
          margin-bottom: 8px;
          padding-left: 32px;
        }

        .hazard-suggestion {
          background: #F6FFED;
          padding: 12px;
          border-radius: 6px;
          margin-left: 32px;
          font-size: 13px;
          color: #52C41A;

          .suggestion-label {
            font-weight: 500;
          }
        }
      }
    }
  }

  .ai-safe {
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 40px;
    background: #F6FFED;
    border-radius: 8px;
    color: #52C41A;
    font-size: 16px;

    .safe-icon {
      font-size: 24px;
      margin-right: 8px;
    }
  }

  .ai-no-detail {
    padding: 16px;
    background: #FFF7E6;
    border-radius: 8px;
    color: #D46B08;
    font-size: 14px;

    p {
      margin: 0;
    }
  }

  .ai-raw {
    .ai-result {
      background: #f5f7fa;
      padding: 16px;
      border-radius: 8px;
      font-size: 13px;
      line-height: 1.6;
      white-space: pre-wrap;
      word-break: break-word;
      margin: 0;
    }
  }

  .ai-result {
    background: #f5f7fa;
    padding: 16px;
    border-radius: 8px;
    font-size: 13px;
    line-height: 1.6;
    white-space: pre-wrap;
    word-break: break-word;
  }

  .log-content {
    .log-user {
      font-weight: 500;
      color: #1890ff;
      margin-right: 8px;
    }

    .log-action {
      color: #333;
    }

    .log-remark {
      display: block;
      color: #999;
      font-size: 13px;
      margin-top: 4px;
    }
  }
}
</style>
