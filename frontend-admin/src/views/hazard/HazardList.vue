<template>
  <div class="page-container">
    <el-alert
      v-if="hasActiveWindows"
      type="warning"
      :closable="false"
      style="margin-bottom: 16px"
    >
      <template #title>
        当前有 {{ activeWindows.length }} 个停工检修窗口进行中，<el-link type="primary" @click="switchToShutdown">查看停工隐患</el-link>
      </template>
    </el-alert>

    <div class="search-bar">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="记录类型">
          <el-select
            v-model="searchForm.recordType"
            placeholder="全部类型"
            clearable
            style="width: 140px"
          >
            <el-option label="全部" :value="null" />
            <el-option label="普通隐患" :value="0" />
            <el-option label="停工窗口隐患" :value="1" />
          </el-select>
        </el-form-item>

        <el-form-item label="停工窗口" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.windowNo"
            placeholder="选择窗口"
            clearable
            filterable
            style="width: 260px"
          >
            <el-option
              v-for="w in allWindows"
              :key="w.id"
              :label="w.windowNo + ' - ' + w.deviceName + (w.status === 0 ? ' (已关闭)' : '')"
              :value="w.windowNo"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="装置" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.deviceCode"
            placeholder="全部装置"
            clearable
            style="width: 140px"
          >
            <el-option label="乙烯裂解一区" value="YLQ1" />
            <el-option label="乙烯裂解二区" value="YLQ2" />
            <el-option label="芳烃抽提" value="FCT" />
            <el-option label="公用工程" value="GY" />
          </el-select>
        </el-form-item>

        <el-form-item label="区域等级" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.areaLevel"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option label="甲类区域" :value="1" />
            <el-option label="乙类区域" :value="2" />
            <el-option label="丙类区域" :value="3" />
            <el-option label="公用工程" :value="4" />
          </el-select>
        </el-form-item>

        <el-form-item label="隐患编号">
          <el-input
            v-model="searchForm.keyword"
            placeholder="编号/描述/上报人"
            clearable
            style="width: 180px"
          />
        </el-form-item>

        <el-form-item label="状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部状态"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in statusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="高风险" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.isHighRisk"
            placeholder="全部"
            clearable
            style="width: 100px"
          >
            <el-option label="是" :value="1" />
            <el-option label="否" :value="0" />
          </el-select>
        </el-form-item>

        <el-form-item label="重点跟踪" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.isFocusTrack"
            placeholder="全部"
            clearable
            style="width: 100px"
          >
            <el-option label="是" :value="1" />
            <el-option label="否" :value="0" />
          </el-select>
        </el-form-item>

        <el-form-item label="逾期" v-if="searchForm.recordType === 1">
          <el-select
            v-model="searchForm.isOverdue"
            placeholder="全部"
            clearable
            style="width: 100px"
          >
            <el-option label="已逾期" :value="1" />
            <el-option label="未逾期" :value="0" />
          </el-select>
        </el-form-item>

        <el-form-item label="日期范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 240px"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
          <el-button type="success" @click="handleExport">
            <el-icon><Download /></el-icon>
            导出
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="batch-bar" v-if="selectedIds.length > 0">
      <div class="batch-info">
        <el-icon><InfoFilled /></el-icon>
        已选择 <span class="selected-count">{{ selectedIds.length }}</span> 条记录
      </div>
      <div class="batch-actions">
        <el-button type="success" @click="handleBatchExport">
          <el-icon><Download /></el-icon>
          批量导出
        </el-button>
        <el-button type="primary" @click="showAssignDialog = true">
          <el-icon><User /></el-icon>
          批量指派
        </el-button>
        <el-button @click="clearSelection">取消选择</el-button>
      </div>
    </div>

    <div class="table-card">
      <el-table
        v-loading="loading"
        :data="tableData"
        stripe
        style="width: 100%"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" align="center" />

        <el-table-column prop="hazardNo" label="隐患编号" width="160" />

        <el-table-column label="类型" width="120" v-if="searchForm.recordType === 1">
          <template #default="{ row }">
            <el-tag size="small" type="info">{{ row.recordTypeText }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="windowNo" label="窗口编号" width="200" v-if="searchForm.recordType === 1" show-overflow-tooltip />

        <el-table-column label="上报图片" width="100">
          <template #default="{ row }">
            <el-image
              v-if="row.images && row.images.length > 0"
              :src="row.images[0].imageUrl"
              :preview-src-list="row.images.map(img => img.imageUrl)"
              fit="cover"
              style="width: 60px; height: 60px; border-radius: 4px"
            />
            <span v-else class="text-placeholder">无图片</span>
          </template>
        </el-table-column>

        <el-table-column prop="description" label="隐患描述" min-width="200" show-overflow-tooltip />

        <el-table-column prop="shutdownCategoryText" label="停工分类" width="160" v-if="searchForm.recordType === 1" show-overflow-tooltip />

        <el-table-column label="区域等级" width="100" v-if="searchForm.recordType === 1">
          <template #default="{ row }">
            <span>{{ row.areaLevelText || '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="checkPoint" label="检查点位" width="120" v-if="searchForm.recordType === 1" show-overflow-tooltip />

        <el-table-column label="高风险" width="80" v-if="searchForm.recordType === 1">
          <template #default="{ row }">
            <el-tag v-if="row.isHighRisk === 1" type="danger" size="small">高风险</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="重点跟踪" width="90" v-if="searchForm.recordType === 1">
          <template #default="{ row }">
            <el-tag v-if="row.isFocusTrack === 1" type="warning" size="small">跟踪</el-tag>
          </template>
        </el-table-column>

        <el-table-column label="逾期" width="80" v-if="searchForm.recordType === 1">
          <template #default="{ row }">
            <el-tag v-if="row.isOverdue === 1" type="danger" size="small">逾期</el-tag>
            <span v-else-if="row.deadlineText">{{ row.deadlineText }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="followUpCount" label="跟进次数" width="90" v-if="searchForm.recordType === 1" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.followUpCount > 0" type="info" size="small">{{ row.followUpCount }}次</el-tag>
            <span v-else>0</span>
          </template>
        </el-table-column>

        <el-table-column prop="reporterName" label="上报人" width="100" />

        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span :class="['status-tag', getStatusClass(row.status)]">
              {{ getStatusText(row.status) }}
            </span>
          </template>
        </el-table-column>

        <el-table-column prop="createTime" label="上报时间" width="160">
          <template #default="{ row }">
            {{ formatDate(row.createTime) }}
          </template>
        </el-table-column>

        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">查看详情</el-button>
            <el-button
              v-if="canSubmitApproval(row)"
              type="warning"
              link
              @click="handleSubmitApproval(row)"
            >提交审批</el-button>
            <el-button
              v-if="canApprove(row)"
              type="success"
              link
              @click="handleApprove(row)"
            >审批</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="pagination.current"
        v-model:page-size="pagination.size"
        :total="pagination.total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadData"
        @current-change="loadData"
      />
    </div>

    <el-dialog
      v-model="showAssignDialog"
      title="批量指派整改人"
      width="500px"
    >
      <el-form :model="assignForm" label-width="100px">
        <el-form-item label="选择整改人">
          <el-select
            v-model="assignForm.assigneeId"
            placeholder="请选择整改人"
            style="width: 100%"
            filterable
          >
            <el-option
              v-for="user in userList"
              :key="user.id"
              :label="user.nickname"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAssignDialog = false">取消</el-button>
        <el-button type="primary" @click="handleBatchAssign" :loading="assignLoading">确认指派</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="showApproveDialog"
      title="隐患审批"
      width="500px"
    >
      <div class="approve-info">
        <p><strong>隐患编号：</strong>{{ currentHazard?.hazardNo }}</p>
        <p><strong>隐患描述：</strong>{{ currentHazard?.description }}</p>
        <p><strong>严重度：</strong>{{ getSeverityText(currentHazard?.severity) }}</p>
      </div>
      <el-divider />
      <el-form :model="approveForm" label-width="100px">
        <el-form-item label="审批结果">
          <el-radio-group v-model="approveForm.passed">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审批备注">
          <el-input
            v-model="approveForm.remark"
            type="textarea"
            :rows="3"
            placeholder="请输入审批备注"
          />
        </el-form-item>
      </el-form>
      <div v-if="approvalRecords.length > 0">
        <el-divider content-position="left">审批记录</el-divider>
        <div class="approval-records">
          <div v-for="record in approvalRecords" :key="record.id" class="approval-record">
            <div class="record-header">
              <span class="record-level">第{{ record.approvalLevel }}级审批</span>
              <span :class="['record-result', record.approvalResult === 1 ? 'passed' : 'rejected']">
                {{ record.approvalResultName }}
              </span>
            </div>
            <div class="record-info">
              <span>审批人：{{ record.approverName }}</span>
              <span>时间：{{ formatDate(record.approvalTime) }}</span>
            </div>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="showApproveDialog = false">取消</el-button>
        <el-button type="primary" @click="handleDoApprove" :loading="approveLoading">确认审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getHazardList,
  exportHazards,
  batchExportHazards,
  batchAssignHazards,
  submitApproval,
  approveHazard,
  getApprovalRecords,
  getActiveShutdownWindows,
  getShutdownWindows
} from '@/api/hazard'
import { getUserList } from '@/api/user'
import dayjs from 'dayjs'

const router = useRouter()

const loading = ref(false)
const assignLoading = ref(false)
const approveLoading = ref(false)

const searchForm = reactive({
  keyword: '',
  status: null,
  recordType: 0,
  windowNo: null,
  deviceCode: null,
  areaLevel: null,
  isHighRisk: null,
  isFocusTrack: null,
  isOverdue: null
})

const dateRange = ref([])
const statusOptions = [
  { label: '待处理', value: 0 },
  { label: '已推送', value: 1 },
  { label: '整改中', value: 2 },
  { label: '待复查', value: 3 },
  { label: '待验收', value: 4 },
  { label: '已闭环', value: 5 },
  { label: '待复核', value: 7 }
]

const tableData = ref([])
const pagination = reactive({ current: 1, size: 10, total: 0 })
const selectedIds = ref([])
const userList = ref([])
const showAssignDialog = ref(false)
const assignForm = reactive({ assigneeId: null })
const showApproveDialog = ref(false)
const currentHazard = ref(null)
const approvalRecords = ref([])
const approveForm = reactive({ passed: true, remark: '' })

const activeWindows = ref([])
const allWindows = ref([])
const hasActiveWindows = computed(() => activeWindows.value.length > 0)

function switchToShutdown() {
  searchForm.recordType = 1
  handleSearch()
}

async function loadData() {
  loading.value = true
  try {
    const params = {
      current: pagination.current,
      size: pagination.size,
      keyword: searchForm.keyword || undefined,
      status: searchForm.status ?? undefined,
      recordType: searchForm.recordType ?? undefined,
      windowNo: searchForm.windowNo || undefined,
      deviceCode: searchForm.deviceCode || undefined,
      areaLevel: searchForm.areaLevel ?? undefined,
      isHighRisk: searchForm.isHighRisk ?? undefined,
      isFocusTrack: searchForm.isFocusTrack ?? undefined,
      isOverdue: searchForm.isOverdue ?? undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined
    }
    const res = await getHazardList(params)
    tableData.value = res.records
    pagination.total = res.total
  } catch (error) {
    console.error('加载数据失败:', error)
  } finally {
    loading.value = false
  }
}

async function loadUserList() {
  try {
    const res = await getUserList({ current: 1, size: 1000 })
    userList.value = res.records || []
  } catch (error) {
    console.error('加载用户列表失败:', error)
  }
}

async function loadWindows() {
  try {
    const [active, all] = await Promise.all([
      getActiveShutdownWindows(),
      getShutdownWindows()
    ])
    activeWindows.value = active || []
    allWindows.value = all || []
  } catch (e) {
    console.error(e)
  }
}

function handleSearch() {
  pagination.current = 1
  loadData()
}

function handleReset() {
  searchForm.keyword = ''
  searchForm.status = null
  searchForm.recordType = null
  searchForm.windowNo = null
  searchForm.deviceCode = null
  searchForm.areaLevel = null
  searchForm.isHighRisk = null
  searchForm.isFocusTrack = null
  searchForm.isOverdue = null
  dateRange.value = []
  pagination.current = 1
  loadData()
}

async function handleExport() {
  try {
    ElMessage.info('正在导出...')
    const params = {
      keyword: searchForm.keyword || undefined,
      status: searchForm.status ?? undefined,
      recordType: searchForm.recordType ?? undefined,
      windowNo: searchForm.windowNo || undefined,
      deviceCode: searchForm.deviceCode || undefined,
      areaLevel: searchForm.areaLevel ?? undefined,
      isHighRisk: searchForm.isHighRisk ?? undefined,
      isFocusTrack: searchForm.isFocusTrack ?? undefined,
      isOverdue: searchForm.isOverdue ?? undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined
    }
    const response = await exportHazards(params)
    const blob = new Blob([response.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `隐患列表_${dayjs().format('YYYYMMDD_HHmmss')}.xlsx`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (error) {
    ElMessage.error('导出失败')
  }
}

function handleView(row) {
  router.push(`/hazard/${row.id}`)
}

function handleSelectionChange(selection) {
  selectedIds.value = selection.map(item => item.id)
}

function clearSelection() {
  selectedIds.value = []
}

async function handleBatchExport() {
  if (selectedIds.value.length === 0) {
    ElMessage.warning('请先选择要导出的记录')
    return
  }
  try {
    ElMessage.info('正在导出...')
    const response = await batchExportHazards(selectedIds.value)
    const blob = new Blob([response.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `隐患数据_${dayjs().format('YYYYMMDD_HHmmss')}.xlsx`
    link.click()
    window.URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
    clearSelection()
  } catch (error) {
    ElMessage.error('导出失败')
  }
}

async function handleBatchAssign() {
  if (!assignForm.assigneeId) {
    ElMessage.warning('请选择整改人')
    return
  }
  assignLoading.value = true
  try {
    await batchAssignHazards(selectedIds.value, assignForm.assigneeId)
    ElMessage.success('指派成功')
    showAssignDialog.value = false
    assignForm.assigneeId = null
    clearSelection()
    loadData()
  } catch (error) {
    ElMessage.error('指派失败')
  } finally {
    assignLoading.value = false
  }
}

function canSubmitApproval(row) {
  const severity = row.severity || 1
  const approvalStatus = row.approvalStatus ?? 0
  return severity >= 2 && approvalStatus === 0
}

function canApprove(row) {
  const approvalStatus = row.approvalStatus ?? 0
  return approvalStatus === 1 || approvalStatus === 2
}

async function handleSubmitApproval(row) {
  try {
    await ElMessageBox.confirm(`确定要提交隐患【${row.hazardNo}】的审批吗？`, '提示', { type: 'warning' })
    await submitApproval(row.id)
    ElMessage.success('提交审批成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') ElMessage.error('提交失败')
  }
}

async function handleApprove(row) {
  currentHazard.value = row
  approveForm.passed = true
  approveForm.remark = ''
  try {
    approvalRecords.value = await getApprovalRecords(row.id)
  } catch { approvalRecords.value = [] }
  showApproveDialog.value = true
}

async function handleDoApprove() {
  approveLoading.value = true
  try {
    await approveHazard(currentHazard.value.id, approveForm.passed, approveForm.remark)
    ElMessage.success('审批成功')
    showApproveDialog.value = false
    loadData()
  } catch { ElMessage.error('审批失败') }
  finally { approveLoading.value = false }
}

function getStatusText(status) {
  const map = { 0:'待处理', 1:'已推送', 2:'整改中', 3:'待复查', 4:'待验收', 5:'已闭环', 7:'待复核' }
  return map[status] || '未知'
}

function getStatusClass(status) {
  const map = { 0:'status-pending', 1:'status-pushed', 2:'status-rectifying', 3:'status-reviewing', 4:'status-accepting', 5:'status-closed', 7:'status-rechecking' }
  return map[status] || ''
}

function getSeverityText(severity) {
  const map = { 1:'一般', 2:'较大', 3:'重大', 4:'特别重大' }
  return map[severity] || '一般'
}

function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => {
  loadData()
  loadUserList()
  loadWindows()
})
</script>

<style lang="scss" scoped>
.text-placeholder { color: #999; font-size: 12px; }

.batch-bar {
  display: flex; justify-content: space-between; align-items: center;
  padding: 12px 20px; margin-bottom: 16px;
  background: linear-gradient(90deg, #E6F7FF 0%, #BAE7FF 100%);
  border-radius: 8px; border: 1px solid #91D5FF;
  .batch-info { display: flex; align-items: center; gap: 8px; color: #1890FF; font-size: 14px; }
  .selected-count { font-weight: 600; font-size: 16px; }
  .batch-actions { display: flex; gap: 12px; }
}

.status-tag { display: inline-block; padding: 4px 12px; border-radius: 12px; font-size: 12px; font-weight: 500; }
.status-pending { background: #FFF7E6; color: #D46B08; }
.status-pushed { background: #E6F7FF; color: #1890FF; }
.status-rectifying { background: #F9F0FF; color: #722ED1; }
.status-reviewing { background: #E6FFFB; color: #13C2C2; }
.status-accepting { background: #FFFBE6; color: #D48806; }
.status-closed { background: #F6FFED; color: #52C41A; }
.status-rechecking { background: #FFF0F6; color: #EB2F96; }

.approve-info p { margin: 8px 0; color: #666; strong { color: #333; } }
.approval-records { max-height: 300px; overflow-y: auto; }
.approval-record {
  padding: 12px; margin-bottom: 12px; background: #FAFAFA; border-radius: 8px; border-left: 3px solid #1890FF;
  .record-header { display: flex; justify-content: space-between; margin-bottom: 8px; }
  .record-level { font-weight: 600; color: #333; }
  .record-result { padding: 2px 8px; border-radius: 4px; font-size: 12px;
    &.passed { background: #F6FFED; color: #52C41A; }
    &.rejected { background: #FFF1F0; color: #FF4D4F; }
  }
  .record-info { display: flex; gap: 20px; font-size: 13px; color: #666; }
}
</style>
