<template>
  <div class="page-container">
    <div class="page-header">
      <el-button @click="$router.back()">
        <el-icon><ArrowLeft /></el-icon>
        返回
      </el-button>
    </div>

    <div v-loading="loading" class="detail-container">
      <el-alert v-if="detail.isHighRisk === 1" type="error" :closable="false" style="margin-bottom: 16px">
        <template #title>⚠️ 高风险隐患 - 需经复核后方可验收</template>
      </el-alert>
      <el-alert v-if="detail.isFocusTrack === 1" type="warning" :closable="false" style="margin-bottom: 16px">
        <template #title>🔴 重点跟踪 - 48小时内多次复核不通过</template>
      </el-alert>
      <el-alert v-if="detail.isOverdue === 1" type="error" :closable="false" style="margin-bottom: 16px">
        <template #title>⏰ 已逾期 {{ detail.overdueDurationText }}</template>
      </el-alert>

      <div class="card" v-if="detail.recordType >= 1">
        <h3 class="card-title">停工窗口信息</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="窗口编号">{{ detail.windowNo }}</el-descriptions-item>
          <el-descriptions-item label="装置">{{ detail.deviceName }}</el-descriptions-item>
          <el-descriptions-item label="区域等级">{{ detail.areaLevelText }}</el-descriptions-item>
          <el-descriptions-item label="检查点位">{{ detail.checkPoint }}</el-descriptions-item>
          <el-descriptions-item label="隐患分类">{{ detail.shutdownCategoryText }}</el-descriptions-item>
          <el-descriptions-item label="整改截止">
            <span :style="{ color: detail.isOverdue === 1 ? '#FF4D4F' : '' }">{{ detail.deadlineText }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="card">
        <h3 class="card-title">基本信息</h3>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="隐患编号">{{ detail.hazardNo }}</el-descriptions-item>
          <el-descriptions-item label="上报人">{{ detail.reporterName }}</el-descriptions-item>
          <el-descriptions-item label="上报时间">{{ formatDate(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <span :class="['status-tag', getStatusClass(detail.status)]">{{ getStatusText(detail.status) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="当前层级">{{ detail.currentLevel }}级</el-descriptions-item>
          <el-descriptions-item label="当前处理人">{{ detail.assigneeName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="隐患描述" :span="3">{{ detail.description }}</el-descriptions-item>
        </el-descriptions>
      </div>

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

      <div class="card" v-if="rectifyImages.length > 0">
        <h3 class="card-title">整改图片</h3>
        <div class="image-list">
          <el-image
            v-for="(img, index) in rectifyImages"
            :key="'r' + index"
            :src="img.imageUrl"
            :preview-src-list="rectifyImages.map(i => i.imageUrl)"
            fit="cover"
            class="image-item"
          />
        </div>
      </div>

      <div class="card" v-if="beforeImages.length > 0">
        <h3 class="card-title">整改前图片</h3>
        <div class="image-list">
          <el-image
            v-for="(img, index) in beforeImages"
            :key="'b' + index"
            :src="img.imageUrl"
            :preview-src-list="beforeImages.map(i => i.imageUrl)"
            fit="cover"
            class="image-item"
          />
        </div>
      </div>

      <div class="card" v-if="afterImages.length > 0">
        <h3 class="card-title">整改后图片</h3>
        <div class="image-list">
          <el-image
            v-for="(img, index) in afterImages"
            :key="'a' + index"
            :src="img.imageUrl"
            :preview-src-list="afterImages.map(i => i.imageUrl)"
            fit="cover"
            class="image-item"
          />
        </div>
      </div>

      <div v-if="detail.aiAnalysis" class="card">
        <h3 class="card-title">AI分析结果</h3>
        <div v-if="parsedAiAnalysis && parsedAiAnalysis.hasHazard" class="ai-result-content">
          <div class="ai-severity">
            <span class="label">风险等级：</span>
            <span :class="['severity-tag', parsedAiAnalysis.severity]">{{ getSeverityText(parsedAiAnalysis.severity) }}</span>
          </div>
        </div>
        <div v-else class="ai-safe">
          <el-icon class="safe-icon"><CircleCheck /></el-icon>
          <span>未检测到明显安全隐患</span>
        </div>
      </div>

      <div v-if="detail.regulations?.length" class="card">
        <h3 class="card-title">违反法规</h3>
        <el-table :data="detail.regulations" stripe>
          <el-table-column prop="code" label="编号" width="120" />
          <el-table-column prop="title" label="标题" width="200" />
          <el-table-column prop="content" label="内容" show-overflow-tooltip />
        </el-table>
      </div>

      <div v-if="detail.rectifyDesc" class="card">
        <h3 class="card-title">整改信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="整改人">{{ detail.rectifyUserName }}</el-descriptions-item>
          <el-descriptions-item label="整改时间">{{ formatDate(detail.rectifyTime) }}</el-descriptions-item>
          <el-descriptions-item label="整改说明" :span="2">{{ detail.rectifyDesc }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="card" v-if="detail.recheckRecords && detail.recheckRecords.length > 0">
        <h3 class="card-title">复核记录</h3>
        <el-table :data="detail.recheckRecords" stripe>
          <el-table-column prop="recheckUserName" label="复核人" width="120" />
          <el-table-column label="结果" width="100">
            <template #default="{ row }">
              <el-tag :type="row.recheckResult === 1 ? 'success' : 'danger'">{{ row.recheckResultText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="recheckTimeText" label="时间" width="180" />
          <el-table-column prop="recheckRemark" label="备注" show-overflow-tooltip />
        </el-table>
      </div>

      <div v-if="detail.reviewUserId" class="card">
        <h3 class="card-title">复查信息</h3>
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
        <h3 class="card-title">验收信息</h3>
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

      <div class="card" v-if="detail.followUps && detail.followUps.length > 0">
        <h3 class="card-title">跟进记录 ({{ detail.followUps.length }})</h3>
        <div class="followup-list">
          <div v-for="fu in detail.followUps" :key="fu.id" class="followup-item">
            <div class="followup-header">
              <span class="followup-user">{{ fu.reporterName }}</span>
              <span class="followup-time">{{ fu.reportTimeText }}</span>
            </div>
            <div class="followup-desc" v-if="fu.supplementaryDesc">{{ fu.supplementaryDesc }}</div>
            <div class="followup-images" v-if="fu.imageUrls && fu.imageUrls.length > 0">
              <el-image
                v-for="(url, i) in fu.imageUrls"
                :key="i"
                :src="url"
                :preview-src-list="fu.imageUrls"
                :initial-index="i"
                fit="cover"
                class="followup-img"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="card" v-if="followUpCount > 0">
        <h3 class="card-title">跟进统计</h3>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="跟进次数">{{ followUpCount }}次</el-descriptions-item>
          <el-descriptions-item label="记录类型">{{ detail.recordTypeText }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="card" v-if="timeline.length > 0">
        <h3 class="card-title">完整流转时间线</h3>
        <el-timeline>
          <el-timeline-item
            v-for="(item, index) in timeline"
            :key="index"
            :timestamp="item.timeText"
            placement="top"
            :type="getTimelineType(item.action)"
          >
            <div class="timeline-content">
              <span class="timeline-user">{{ item.userName }}</span>
              <span class="timeline-action">{{ item.actionName }}</span>
              <span v-if="item.result" class="timeline-result">{{ item.result }}</span>
              <span v-if="item.content" class="timeline-remark">{{ item.content }}</span>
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
const loading = ref(false)
const detail = ref({})

const reportImages = computed(() => detail.value.images || [])
const rectifyImages = computed(() => detail.value.rectifyImages || [])
const beforeImages = computed(() => detail.value.beforeImages || [])
const afterImages = computed(() => detail.value.afterImages || [])
const timeline = computed(() => detail.value.timeline || [])
const followUpCount = computed(() => detail.value.followUpCount || 0)

const parsedAiAnalysis = computed(() => {
  if (!detail.value.aiAnalysis) return null
  try {
    let result = detail.value.aiAnalysis
    if (typeof result === 'string') {
      const jsonMatch = result.match(/\{[\s\S]*\}/)
      if (jsonMatch) result = JSON.parse(jsonMatch[0])
      else result = JSON.parse(result)
    }
    return {
      hasHazard: result.hasHazard === true,
      severity: result.severity || 'safe'
    }
  } catch { return null }
})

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

function getStatusText(status) {
  const map = { 0:'待处理', 1:'已推送', 2:'整改中', 3:'待复查', 4:'待验收', 5:'已闭环', 7:'待复核' }
  return map[status] || '未知'
}

function getStatusClass(status) {
  const map = { 0:'status-pending', 1:'status-pushed', 2:'status-rectifying', 3:'status-reviewing', 4:'status-accepting', 5:'status-closed', 7:'status-rechecking' }
  return map[status] || ''
}

function getTimelineType(action) {
  if (action === 'accept' || action === 'merge_approve') return 'success'
  if (action === 'recheck' || action === 'review') return 'primary'
  if (action === 'follow_up' || action === 'merge_request') return 'warning'
  if (action === 'merge_reject') return 'danger'
  return ''
}

function getSeverityText(severity) {
  const map = { 'high':'高危', 'medium':'中危', 'low':'低危', 'safe':'安全' }
  return map[severity] || '未知'
}

function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => { loadDetail() })
</script>

<style lang="scss" scoped>
.detail-container {
  .card {
    margin-bottom: 20px;
    .card-title {
      font-size: 16px; font-weight: 600; color: #333;
      margin-bottom: 16px; padding-bottom: 12px; border-bottom: 1px solid #eee;
    }
  }

  .image-list {
    display: flex; flex-wrap: wrap; gap: 12px;
    .image-item { width: 120px; height: 120px; border-radius: 8px; cursor: pointer; }
    .no-image { color: #999; font-size: 14px; }
  }

  .followup-list {
    .followup-item {
      padding: 16px; background: #FAFAFA; border-radius: 8px;
      border-left: 4px solid #1890FF; margin-bottom: 12px;
      &:last-child { margin-bottom: 0; }
      .followup-header { display: flex; justify-content: space-between; margin-bottom: 8px; }
      .followup-user { font-weight: 600; color: #333; }
      .followup-time { font-size: 13px; color: #999; }
      .followup-desc { font-size: 14px; color: #666; line-height: 1.6; margin-bottom: 8px; }
      .followup-images { display: flex; gap: 8px; flex-wrap: wrap; }
      .followup-img { width: 80px; height: 80px; border-radius: 4px; }
    }
  }

  .status-tag { display: inline-block; padding: 4px 12px; border-radius: 12px; font-size: 12px; font-weight: 500; }
  .status-pending { background: #FFF7E6; color: #D46B08; }
  .status-pushed { background: #E6F7FF; color: #1890FF; }
  .status-rectifying { background: #F9F0FF; color: #722ED1; }
  .status-reviewing { background: #E6FFFB; color: #13C2C2; }
  .status-accepting { background: #FFFBE6; color: #D48806; }
  .status-closed { background: #F6FFED; color: #52C41A; }
  .status-rechecking { background: #FFF0F6; color: #EB2F96; }

  .timeline-content {
    .timeline-user { font-weight: 500; color: #1890ff; margin-right: 8px; }
    .timeline-action { color: #333; }
    .timeline-result {
      display: inline-block;
      margin-left: 8px;
      padding: 2px 8px;
      border-radius: 4px;
      font-size: 12px;
      font-weight: 500;
      background: #f0f0f0;
      color: #666;
    }
    .timeline-remark { display: block; color: #999; font-size: 13px; margin-top: 4px; }
  }

  .severity-tag {
    display: inline-block; padding: 4px 12px; border-radius: 12px; font-size: 12px; font-weight: 500;
    &.high { background: #FFF1F0; color: #FF4D4F; }
    &.medium { background: #FFF7E6; color: #FA8C16; }
    &.low { background: #FFFBE6; color: #D48806; }
    &.safe { background: #F6FFED; color: #52C41A; }
  }
}
</style>
