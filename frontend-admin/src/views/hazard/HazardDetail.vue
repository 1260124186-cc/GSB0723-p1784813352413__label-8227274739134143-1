<template>
  <div class="page-container">
    <div class="page-header">
      <el-button @click="$router.back()">
        <el-icon><ArrowLeft /></el-icon>
        返回
      </el-button>
      <el-button v-if="canRecheck" type="danger" @click="handleRecheck" style="margin-left: 12px">
        高风险复核
      </el-button>
    </div>

    <div v-loading="loading" class="detail-container">
      <!-- 顶部风险提示(停工高风险/重点跟踪/逾期) -->
      <div v-if="detail.shutdownFlag === 1" class="shutdown-banner">
        <el-tag v-if="detail.highRisk === 1" type="danger" effect="dark" size="large">高风险</el-tag>
        <el-tag v-if="detail.keyTrack === 1" type="warning" effect="dark" size="large">重点跟踪</el-tag>
        <el-tag v-if="detail.isOverdue === 1 && detail.status !== 5" type="danger" size="large">
          已逾期 {{ detail.overdueDurationText }}
        </el-tag>
        <span class="window-label">停工窗口：{{ detail.windowNo }}</span>
      </div>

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
      <div v-if="detail.shutdownFlag === 1" class="card">
        <h3 class="card-title">停工窗口信息</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="窗口编号">{{ detail.windowNo }}</el-descriptions-item>
          <el-descriptions-item label="装置">{{ detail.deviceName }}</el-descriptions-item>
          <el-descriptions-item label="区域等级">{{ detail.areaLevel }}类</el-descriptions-item>
          <el-descriptions-item label="检查点位">{{ detail.checkPoint }}</el-descriptions-item>
          <el-descriptions-item label="停工分类">{{ detail.shutdownCategoryName }}</el-descriptions-item>
          <el-descriptions-item label="是否高风险">
            <el-tag :type="detail.highRisk === 1 ? 'danger' : 'info'">{{ detail.highRisk === 1 ? '是' : '否' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="整改时限">
            <span :class="{ 'overdue-text': detail.isOverdue === 1 && detail.status !== 5 }">
              {{ detail.rectifyDeadlineText || '-' }}
            </span>
            <el-tag
              v-if="detail.rectifyDeadlineText"
              size="small"
              :type="detail.manualDeadline === 1 ? 'warning' : 'info'"
              effect="plain"
              style="margin-left: 8px"
            >{{ detail.deadlineSourceText }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="是否重点跟踪">
            <el-tag :type="detail.keyTrack === 1 ? 'warning' : 'info'">{{ detail.keyTrack === 1 ? '是' : '否' }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="跟进条数">{{ detail.followupCount || 0 }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 跟进列表 -->
      <div v-if="detail.followups && detail.followups.length" class="card">
        <h3 class="card-title">跟进补充上报 ({{ detail.followupCount }})</h3>
        <el-timeline>
          <el-timeline-item
            v-for="f in detail.followups"
            :key="f.id"
            :timestamp="f.reportTimeText"
            placement="top"
          >
            <div class="followup-block">
              <div><strong>{{ f.reporterName }}</strong> 补充上报</div>
              <div v-if="f.supplementDesc" class="followup-desc">{{ f.supplementDesc }}</div>
              <div v-if="f.imageUrlList && f.imageUrlList.length" class="followup-imgs">
                <el-image
                  v-for="(img, idx) in f.imageUrlList"
                  :key="idx"
                  :src="img"
                  :preview-src-list="f.imageUrlList"
                  :initial-index="idx"
                  fit="cover"
                  class="followup-img"
                />
              </div>
            </div>
          </el-timeline-item>
        </el-timeline>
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

        <!-- 停工整改前后对比 -->
        <template v-if="detail.shutdownFlag === 1">
          <h4 class="sub-title" v-if="beforeRectifyImages.length">整改前</h4>
          <div class="image-list" v-if="beforeRectifyImages.length">
            <el-image
              v-for="(img, index) in beforeRectifyImages"
              :key="'b' + index"
              :src="img.imageUrl"
              :preview-src-list="beforeRectifyImages.map(i => i.imageUrl)"
              :initial-index="index"
              fit="cover"
              class="image-item"
            />
          </div>
          <h4 class="sub-title" v-if="afterRectifyImages.length">整改后</h4>
          <div class="image-list" v-if="afterRectifyImages.length">
            <el-image
              v-for="(img, index) in afterRectifyImages"
              :key="'a' + index"
              :src="img.imageUrl"
              :preview-src-list="afterRectifyImages.map(i => i.imageUrl)"
              :initial-index="index"
              fit="cover"
              class="image-item"
            />
          </div>
        </template>

        <!-- 普通整改图片 -->
        <template v-else>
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
        </template>
      </div>

      <!-- 复核信息(停工高风险) -->
      <div v-if="detail.recheckStatus === 2 || detail.recheckStatus === 3" class="card">
        <h3 class="card-title">复核信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="复核人">{{ detail.recheckUserName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="复核时间">{{ formatDate(detail.recheckTime) }}</el-descriptions-item>
          <el-descriptions-item label="复核结论">
            <el-tag :type="detail.recheckStatus === 2 ? 'success' : 'danger'">
              {{ detail.lastRecheckResultText }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.recheckRemark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 复查/验收信息 -->
      <div v-if="detail.reviewUserId || detail.acceptUserId" class="card">
        <h3 class="card-title">复查/验收信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item v-if="detail.reviewUserId" label="复查人">{{ detail.reviewUserName }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.reviewUserId" label="复查时间">{{ formatDate(detail.reviewTime) }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.acceptUserId" label="验收人">{{ detail.acceptUserName }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.acceptUserId" label="验收时间">{{ formatDate(detail.acceptTime) }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.acceptResult != null" label="验收结果" :span="2">
            <el-tag :type="detail.acceptResult === 1 ? 'success' : 'danger'">
              {{ detail.acceptResult === 1 ? '通过' : '不通过' }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 流转时间线 -->
      <div v-if="detail.timeline && detail.timeline.length" class="card">
        <h3 class="card-title">流转时间线</h3>
        <el-timeline>
          <el-timeline-item
            v-for="log in detail.timeline"
            :key="log.id"
            :timestamp="log.createTimeText"
            placement="top"
          >
            <div class="log-content">
              <el-tag size="small" type="info" style="margin-right: 8px">{{ log.actionName }}</el-tag>
              <span class="log-user">{{ log.userName }}</span>
              <span class="log-action-txt">{{ log.content }}</span>
              <div v-if="log.remark" class="log-remark">{{ log.remark }}</div>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { getHazardDetail, recheckHazard } from '@/api/hazard'
import dayjs from 'dayjs'

const route = useRoute()

const loading = ref(false)
const detail = ref({})

const reportImages = computed(() => (detail.value.images || []).filter(img => img.type === 1))
const rectifyImages = computed(() => (detail.value.images || []).filter(img => img.type === 2))
const beforeRectifyImages = computed(() => detail.value.beforeRectifyImages || [])
const afterRectifyImages = computed(() => detail.value.afterRectifyImages || [])

const canRecheck = computed(() => detail.value.status === 7)

const parsedAiAnalysis = computed(() => {
  if (!detail.value.aiAnalysis) return null
  try {
    let result = detail.value.aiAnalysis
    if (typeof result === 'string') {
      const jsonMatch = result.match(/\{[\s\S]*\}/)
      if (jsonMatch) result = JSON.parse(jsonMatch[0])
      else result = JSON.parse(result)
    }
    const hazards = Array.isArray(result.hazards) ? result.hazards : []
    return {
      hasHazard: result.hasHazard === true || hazards.length > 0,
      severity: result.severity || (hazards.length > 0 ? 'medium' : 'safe'),
      hazards
    }
  } catch (e) {
    return null
  }
})

async function loadDetail() {
  loading.value = true
  try {
    detail.value = await getHazardDetail(route.params.id)
  } catch (error) {
    console.error('加载详情失败:', error)
  } finally {
    loading.value = false
  }
}

// 复核(后台)
async function handleRecheck() {
  try {
    const { value } = await ElMessageBox.prompt('请输入复核意见（不通过时必填）', `高风险复核【${detail.value.hazardNo}】`, {
      confirmButtonText: '复核通过',
      cancelButtonText: '复核不通过',
      distinguishCancelAndClose: true,
      inputType: 'textarea',
      inputPlaceholder: '可填写复核意见'
    })
    await recheckHazard(detail.value.id, true, value || '')
    ElMessage.success('复核通过')
    loadDetail()
  } catch (action) {
    if (action === 'cancel') {
      try {
        const { value: reason } = await ElMessageBox.prompt('请填写复核不通过原因（至少5个字）', '复核不通过', {
          confirmButtonText: '确认退回整改',
          cancelButtonText: '取消',
          inputType: 'textarea',
          inputPlaceholder: '请说明不通过原因',
          inputValidator: (v) => !!v && v.trim().length >= 5
        })
        await recheckHazard(detail.value.id, false, reason)
        ElMessage.success('已退回整改')
        loadDetail()
      } catch (e) { /* cancelled */ }
    }
  }
}

function getStatusText(status) {
  const map = { 0: '待处理', 1: '已推送', 2: '整改中', 3: '待复查', 4: '待验收', 5: '已闭环', 6: '已驳回', 7: '待复核' }
  return map[status] || '未知'
}
function getStatusClass(status) {
  const map = { 0: 'status-pending', 1: 'status-pushed', 2: 'status-rectifying', 3: 'status-reviewing', 4: 'status-accepting', 5: 'status-closed', 6: 'status-rejected', 7: 'status-rechecking' }
  return map[status] || ''
}
function getSeverityText(severity) {
  return { high: '高危', medium: '中危', low: '低危', safe: '安全' }[severity] || '未知'
}
function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(loadDetail)
</script>

<style lang="scss" scoped>
.page-header {
  margin-bottom: 16px;
  display: flex;
  align-items: center;
}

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

  .shutdown-banner {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 16px 20px;
    margin-bottom: 20px;
    background: linear-gradient(90deg, #FFF1F0 0%, #FFF7E6 100%);
    border-radius: 8px;
    border-left: 4px solid #FF4D4F;
    .window-label {
      margin-left: auto;
      font-size: 13px;
      color: #666;
      font-family: monospace;
    }
  }

  .followup-block {
    .followup-desc { margin-top: 6px; color: #666; }
    .followup-imgs { margin-top: 8px; display: flex; gap: 8px; flex-wrap: wrap; }
    .followup-img { width: 80px; height: 80px; border-radius: 4px; }
  }

  .image-list {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    .image-item { width: 120px; height: 120px; border-radius: 8px; cursor: pointer; }
    .no-image { color: #999; font-size: 14px; }
  }

  .status-tag {
    display: inline-block;
    padding: 4px 12px;
    border-radius: 12px;
    font-size: 12px;
    font-weight: 500;
  }
  .status-pending { background: #FFF7E6; color: #D46B08; }
  .status-pushed { background: #E6F7FF; color: #1890FF; }
  .status-rectifying { background: #F9F0FF; color: #722ED1; }
  .status-reviewing { background: #E6FFFB; color: #13C2C2; }
  .status-accepting { background: #FFFBE6; color: #D48806; }
  .status-closed { background: #F6FFED; color: #52C41A; }
  .status-rejected { background: #FFF1F0; color: #FF4D4F; }
  .status-rechecking { background: #FFF2E8; color: #FA541C; }

  .overdue-text { color: #FF4D4F; font-weight: 600; }

  .ai-result-content {
    .ai-severity { margin-bottom: 16px; .severity-tag { display: inline-block; padding: 4px 12px; border-radius: 12px; font-size: 12px; &.high { background: #FFF1F0; color: #FF4D4F; } &.medium { background: #FFF7E6; color: #FA8C16; } &.low { background: #FFFBE6; color: #D48806; } } }
    .hazard-item { background: #F9F0FF; border-radius: 8px; padding: 12px; margin-bottom: 8px; border-left: 4px solid #722ED1; .hazard-header { display: flex; gap: 8px; align-items: center; margin-bottom: 6px; .hazard-index { width: 22px; height: 22px; background: #722ED1; color: #fff; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 12px; } .hazard-title { font-weight: 600; } } .hazard-desc { color: #666; font-size: 14px; padding-left: 30px; } }
  }

  .log-content {
    .log-user { color: #1890ff; font-weight: 500; margin-right: 8px; }
    .log-action-txt { color: #333; }
    .log-remark { margin-top: 4px; color: #999; font-size: 13px; }
  }
}
</style>
