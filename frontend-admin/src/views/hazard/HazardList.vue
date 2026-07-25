<template>
  <!-- 隐患列表页面 -->
  <div class="page-container">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="隐患编号">
          <el-input
            v-model="searchForm.hazardNo"
            placeholder="请输入隐患编号"
            clearable
            style="width: 160px"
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

        <el-form-item label="严重度">
          <el-select
            v-model="searchForm.severity"
            placeholder="全部严重度"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in severityOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="厂区">
          <el-select
            v-model="searchForm.factoryArea"
            placeholder="全部厂区"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in factoryAreaOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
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

        <el-form-item label="窗口编号">
          <el-input
            v-model="searchForm.windowNo"
            placeholder="停工窗口编号"
            clearable
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="装置">
          <el-select
            v-model="searchForm.deviceCode"
            placeholder="全部装置"
            clearable
            style="width: 150px"
          >
            <el-option
              v-for="item in deviceOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="区域等级">
          <el-select
            v-model="searchForm.areaLevel"
            placeholder="全部区域"
            clearable
            style="width: 130px"
          >
            <el-option
              v-for="item in areaLevelOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="重点跟踪">
          <el-select
            v-model="searchForm.keyTrack"
            placeholder="全部"
            clearable
            style="width: 110px"
          >
            <el-option label="是" :value="1" />
            <el-option label="否" :value="0" />
          </el-select>
        </el-form-item>

        <el-form-item label="逾期">
          <el-select
            v-model="searchForm.overdue"
            placeholder="全部"
            clearable
            style="width: 110px"
          >
            <el-option label="已逾期" :value="1" />
            <el-option label="未逾期" :value="0" />
          </el-select>
        </el-form-item>

        <el-form-item label="仅停工窗口">
          <el-switch v-model="searchForm.shutdownOnly" :active-value="1" :inactive-value="null" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
          <el-button type="success" @click="handleExport">
            <el-icon><Download /></el-icon>
            导出Excel
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 批量操作栏 -->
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
        <el-button @click="clearSelection">
          取消选择
        </el-button>
      </div>
    </div>

    <!-- 数据表格 -->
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

        <el-table-column prop="factoryArea" label="厂区" width="100">
          <template #default="{ row }">
            <span>{{ row.factoryArea || '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="hazardType" label="类型" width="100">
          <template #default="{ row }">
            <span>{{ row.hazardType || '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="severity" label="严重度" width="100">
          <template #default="{ row }">
            <span :class="['severity-tag', getSeverityClass(row.severity)]">
              {{ getSeverityText(row.severity) }}
            </span>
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

        <el-table-column label="窗口编号" width="180">
          <template #default="{ row }">
            <span>{{ row.windowNo || '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="区域等级" width="90">
          <template #default="{ row }">
            <span>{{ row.shutdownWindowId ? (row.areaLevelName || '-') : '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="标记" width="150">
          <template #default="{ row }">
            <el-tag v-if="row.riskLevel === 1" type="danger" size="small" style="margin-right: 4px">高风险</el-tag>
            <el-tag v-if="row.keyTrack === 1" type="warning" size="small" style="margin-right: 4px">重点跟踪</el-tag>
            <el-tag v-if="row.overdue" type="danger" effect="dark" size="small">逾期</el-tag>
            <span v-if="!row.riskLevel && !row.keyTrack && !row.overdue" class="text-placeholder">-</span>
          </template>
        </el-table-column>

        <el-table-column label="审批状态" width="100">
          <template #default="{ row }">
            <span :class="['approval-tag', getApprovalClass(row.approvalStatus)]">
              {{ getApprovalText(row.approvalStatus) }}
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
            <el-button type="primary" link @click="handleView(row)">
              查看详情
            </el-button>
            <el-button
              v-if="canSubmitApproval(row)"
              type="warning"
              link
              @click="handleSubmitApproval(row)"
            >
              提交审批
            </el-button>
            <el-button
              v-if="canApprove(row)"
              type="success"
              link
              @click="handleApprove(row)"
            >
              审批
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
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

    <!-- 批量指派对话框 -->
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
        <el-button type="primary" @click="handleBatchAssign" :loading="assignLoading">
          确认指派
        </el-button>
      </template>
    </el-dialog>

    <!-- 审批对话框 -->
    <el-dialog
      v-model="showApproveDialog"
      title="隐患审批"
      width="500px"
    >
      <div class="approve-info">
        <p><strong>隐患编号：</strong>{{ currentHazard?.hazardNo }}</p>
        <p><strong>隐患描述：</strong>{{ currentHazard?.description }}</p>
        <p><strong>严重度：</strong>{{ getSeverityText(currentHazard?.severity) }}</p>
        <p><strong>当前审批层级：</strong>{{ currentApprovalLevelText }}</p>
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

      <!-- 审批记录 -->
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
            <div v-if="record.approvalRemark" class="record-remark">
              备注：{{ record.approvalRemark }}
            </div>
          </div>
        </div>
      </div>

      <template #footer>
        <el-button @click="showApproveDialog = false">取消</el-button>
        <el-button type="primary" @click="handleDoApprove" :loading="approveLoading">
          确认审批
        </el-button>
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
  getApprovalRecords
} from '@/api/hazard'
import { getUserList } from '@/api/user'
import dayjs from 'dayjs'

const router = useRouter()

// 加载状态
const loading = ref(false)
const assignLoading = ref(false)
const approveLoading = ref(false)

// 搜索表单
const searchForm = reactive({
  hazardNo: '',
  status: null,
  severity: null,
  factoryArea: null,
  windowNo: '',
  deviceCode: null,
  areaLevel: null,
  keyTrack: null,
  overdue: null,
  shutdownOnly: null
})

// 日期范围
const dateRange = ref([])

// 状态选项
const statusOptions = [
  { label: '待处理', value: 0 },
  { label: '已推送', value: 1 },
  { label: '整改中', value: 2 },
  { label: '待复查', value: 3 },
  { label: '待验收', value: 4 },
  { label: '已闭环', value: 5 },
  { label: '已驳回', value: 6 },
  { label: '待复核', value: 7 }
]

// 装置选项
const deviceOptions = [
  { label: '乙烯裂解一区', value: 'YLQ1' },
  { label: '乙烯裂解二区', value: 'YLQ2' },
  { label: '芳烃抽提', value: 'FCT' },
  { label: '公用工程', value: 'GY' }
]

// 区域等级选项(公用工程按装置+班次口径拆出，不再作为区域等级)
const areaLevelOptions = [
  { label: '甲类', value: 1 },
  { label: '乙类', value: 2 },
  { label: '丙类', value: 3 }
]

// 严重度选项
const severityOptions = [
  { label: '一般', value: 1 },
  { label: '较大', value: 2 },
  { label: '重大', value: 3 },
  { label: '特别重大', value: 4 }
]

// 厂区选项
const factoryAreaOptions = [
  { label: '一厂区', value: '一厂区' },
  { label: '二厂区', value: '二厂区' },
  { label: '三厂区', value: '三厂区' },
  { label: '办公区', value: '办公区' },
  { label: '仓储区', value: '仓储区' }
]

// 表格数据
const tableData = ref([])

// 分页
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0
})

// 选中的ID
const selectedIds = ref([])

// 用户列表
const userList = ref([])

// 批量指派对话框
const showAssignDialog = ref(false)
const assignForm = reactive({
  assigneeId: null
})

// 审批对话框
const showApproveDialog = ref(false)
const currentHazard = ref(null)
const approvalRecords = ref([])
const approveForm = reactive({
  passed: true,
  remark: ''
})

// 当前审批层级文本
const currentApprovalLevelText = computed(() => {
  if (!currentHazard.value) return '-'
  const level = currentHazard.value.approvalLevel || 1
  const levelNames = ['', '车间主任', '安全主管', '厂长/经理']
  return `第${level}级 - ${levelNames[level] || '未知'}`
})

// 构造筛选参数（列表与导出同源）
function buildFilterParams() {
  return {
    keyword: searchForm.hazardNo || undefined,
    status: searchForm.status ?? undefined,
    windowNo: searchForm.windowNo || undefined,
    deviceCode: searchForm.deviceCode || undefined,
    areaLevel: searchForm.areaLevel ?? undefined,
    keyTrack: searchForm.keyTrack ?? undefined,
    overdue: searchForm.overdue ?? undefined,
    shutdownOnly: searchForm.shutdownOnly ?? undefined,
    severity: searchForm.severity ?? undefined,
    factoryArea: searchForm.factoryArea || undefined,
    startDate: dateRange.value?.[0] || undefined,
    endDate: dateRange.value?.[1] || undefined
  }
}

// 加载数据
async function loadData() {
  loading.value = true

  try {
    const params = {
      current: pagination.current,
      size: pagination.size,
      ...buildFilterParams()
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

// 加载用户列表
async function loadUserList() {
  try {
    const res = await getUserList({ current: 1, size: 1000 })
    userList.value = res.records || []
  } catch (error) {
    console.error('加载用户列表失败:', error)
  }
}

// 搜索
function handleSearch() {
  pagination.current = 1
  loadData()
}

// 重置
function handleReset() {
  searchForm.hazardNo = ''
  searchForm.status = null
  searchForm.severity = null
  searchForm.factoryArea = null
  searchForm.windowNo = ''
  searchForm.deviceCode = null
  searchForm.areaLevel = null
  searchForm.keyTrack = null
  searchForm.overdue = null
  searchForm.shutdownOnly = null
  dateRange.value = []
  pagination.current = 1
  loadData()
}

// 导出（与列表同源筛选）
async function handleExport() {
  try {
    ElMessage.info('正在导出...')

    const params = buildFilterParams()

    const response = await exportHazards(params)

    const blob = new Blob([response.data], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `隐患列表_${dayjs().format('YYYYMMDD')}.xlsx`
    link.click()
    window.URL.revokeObjectURL(url)

    ElMessage.success('导出成功')
  } catch (error) {
    console.error('导出失败:', error)
    ElMessage.error('导出失败，请重试')
  }
}

// 查看详情
function handleView(row) {
  router.push(`/hazard/${row.id}`)
}

// 选择变化
function handleSelectionChange(selection) {
  selectedIds.value = selection.map(item => item.id)
}

// 清除选择
function clearSelection() {
  selectedIds.value = []
}

// 批量导出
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
    console.error('批量导出失败:', error)
    ElMessage.error('导出失败，请重试')
  }
}

// 批量指派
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
    console.error('批量指派失败:', error)
    ElMessage.error('指派失败，请重试')
  } finally {
    assignLoading.value = false
  }
}

// 判断是否可以提交审批
function canSubmitApproval(row) {
  // 严重度 >= 2（较大及以上）且审批状态为 0（无需审批）或 null
  const severity = row.severity || 1
  const approvalStatus = row.approvalStatus ?? 0
  return severity >= 2 && approvalStatus === 0
}

// 判断是否可以审批
function canApprove(row) {
  // 审批状态为 1（待审批）或 2（审批中）
  const approvalStatus = row.approvalStatus ?? 0
  return approvalStatus === 1 || approvalStatus === 2
}

// 提交审批
async function handleSubmitApproval(row) {
  try {
    await ElMessageBox.confirm(
      `确定要提交隐患【${row.hazardNo}】的审批吗？`,
      '提示',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )

    await submitApproval(row.id)
    ElMessage.success('提交审批成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('提交审批失败:', error)
      ElMessage.error('提交审批失败，请重试')
    }
  }
}

// 审批
async function handleApprove(row) {
  currentHazard.value = row
  approveForm.passed = true
  approveForm.remark = ''

  // 加载审批记录
  try {
    approvalRecords.value = await getApprovalRecords(row.id)
  } catch (error) {
    console.error('加载审批记录失败:', error)
    approvalRecords.value = []
  }

  showApproveDialog.value = true
}

// 执行审批
async function handleDoApprove() {
  approveLoading.value = true
  try {
    await approveHazard(currentHazard.value.id, approveForm.passed, approveForm.remark)
    ElMessage.success('审批成功')
    showApproveDialog.value = false
    loadData()
  } catch (error) {
    console.error('审批失败:', error)
    ElMessage.error('审批失败，请重试')
  } finally {
    approveLoading.value = false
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

// 获取严重度文本
function getSeverityText(severity) {
  const map = {
    1: '一般',
    2: '较大',
    3: '重大',
    4: '特别重大'
  }
  return map[severity] || '一般'
}

// 获取严重度样式类
function getSeverityClass(severity) {
  const map = {
    1: 'severity-general',
    2: 'severity-major',
    3: 'severity-critical',
    4: 'severity-severe'
  }
  return map[severity] || 'severity-general'
}

// 获取审批状态文本
function getApprovalText(approvalStatus) {
  const map = {
    0: '无需审批',
    1: '待审批',
    2: '审批中',
    3: '已通过',
    4: '已驳回'
  }
  return map[approvalStatus] || '无需审批'
}

// 获取审批状态样式类
function getApprovalClass(approvalStatus) {
  const map = {
    0: 'approval-none',
    1: 'approval-pending',
    2: 'approval-processing',
    3: 'approval-approved',
    4: 'approval-rejected'
  }
  return map[approvalStatus] || 'approval-none'
}

// 格式化日期
function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => {
  loadData()
  loadUserList()
})
</script>

<style lang="scss" scoped>
.text-placeholder {
  color: #999;
  font-size: 12px;
}

// 批量操作栏
.batch-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 20px;
  margin-bottom: 16px;
  background: linear-gradient(90deg, #E6F7FF 0%, #BAE7FF 100%);
  border-radius: 8px;
  border: 1px solid #91D5FF;

  .batch-info {
    display: flex;
    align-items: center;
    gap: 8px;
    color: #1890FF;
    font-size: 14px;

    .selected-count {
      font-weight: 600;
      font-size: 16px;
    }
  }

  .batch-actions {
    display: flex;
    gap: 12px;
  }
}

// 状态标签样式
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

.status-rechecking {
  background: #FFF0F6;
  color: #C41D7F;
}

// 严重度标签样式
.severity-tag {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 500;
}

.severity-general {
  background: #F0F0F0;
  color: #666;
}

.severity-major {
  background: #FFF7E6;
  color: #FA8C16;
}

.severity-critical {
  background: #FFF1F0;
  color: #FF4D4F;
}

.severity-severe {
  background: #7B0000;
  color: #fff;
}

// 审批状态标签样式
.approval-tag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
}

.approval-none {
  background: #F0F0F0;
  color: #999;
}

.approval-pending {
  background: #FFF7E6;
  color: #FA8C16;
}

.approval-processing {
  background: #E6F7FF;
  color: #1890FF;
}

.approval-approved {
  background: #F6FFED;
  color: #52C41A;
}

.approval-rejected {
  background: #FFF1F0;
  color: #FF4D4F;
}

// 审批对话框样式
.approve-info {
  p {
    margin: 8px 0;
    color: #666;

    strong {
      color: #333;
    }
  }
}

.approval-records {
  max-height: 300px;
  overflow-y: auto;
}

.approval-record {
  padding: 12px;
  margin-bottom: 12px;
  background: #FAFAFA;
  border-radius: 8px;
  border-left: 3px solid #1890FF;

  &:last-child {
    margin-bottom: 0;
  }

  .record-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;

    .record-level {
      font-weight: 600;
      color: #333;
    }

    .record-result {
      padding: 2px 8px;
      border-radius: 4px;
      font-size: 12px;

      &.passed {
        background: #F6FFED;
        color: #52C41A;
      }

      &.rejected {
        background: #FFF1F0;
        color: #FF4D4F;
      }
    }
  }

  .record-info {
    display: flex;
    gap: 20px;
    font-size: 13px;
    color: #666;
  }

  .record-remark {
    margin-top: 8px;
    padding-top: 8px;
    border-top: 1px dashed #E8E8E8;
    font-size: 13px;
    color: #999;
  }
}
</style>
