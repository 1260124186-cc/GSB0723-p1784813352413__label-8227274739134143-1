<template>
  <!-- 停工窗口管理页面 -->
  <div class="page-container">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true">
        <el-form-item label="装置">
          <el-select v-model="query.deviceCode" placeholder="全部装置" clearable style="width: 160px">
            <el-option
              v-for="item in deviceOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px">
            <el-option label="未开始" :value="0" />
            <el-option label="进行中" :value="1" />
            <el-option label="已结束" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button type="success" @click="openCreateDialog">
            <el-icon><Plus /></el-icon>
            创建停工窗口
          </el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 数据表格 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="tableData" stripe style="width: 100%">
        <el-table-column prop="windowNo" label="窗口编号" width="220" />
        <el-table-column prop="deviceName" label="装置" width="150" />
        <el-table-column label="停工开始" width="180">
          <template #default="{ row }">{{ formatDate(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="停工结束" width="180">
          <template #default="{ row }">{{ formatDate(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openEditDialog(row)">编辑</el-button>
            <el-button
              v-if="row.status !== 2"
              type="danger"
              link
              @click="handleClose(row)"
            >结束窗口</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="pagination.current"
        v-model:page-size="pagination.size"
        :total="pagination.total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadData"
        @current-change="loadData"
      />
    </div>

    <!-- 创建/编辑对话框 -->
    <el-dialog
      v-model="showDialog"
      :title="editMode ? '编辑停工窗口' : '创建停工窗口'"
      width="520px"
    >
      <el-form :model="form" label-width="100px">
        <el-form-item label="装置" required>
          <el-select v-model="form.deviceCode" placeholder="请选择装置" :disabled="editMode" style="width: 100%">
            <el-option
              v-for="item in deviceOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="停工开始">
          <el-date-picker
            v-model="form.startTime"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="停工结束">
          <el-date-picker
            v-model="form.endTime"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择结束时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-if="editMode" label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="未开始" :value="0" />
            <el-option label="进行中" :value="1" />
            <el-option label="已结束" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createShutdownWindow,
  updateShutdownWindow,
  getShutdownWindowList
} from '@/api/shutdownWindow'
import dayjs from 'dayjs'

const loading = ref(false)
const submitting = ref(false)

const deviceOptions = [
  { label: '乙烯裂解一区', value: 'YLQ1' },
  { label: '乙烯裂解二区', value: 'YLQ2' },
  { label: '芳烃抽提', value: 'FCT' },
  { label: '公用工程', value: 'GY' }
]

const query = reactive({
  deviceCode: null,
  status: null
})

const tableData = ref([])
const pagination = reactive({ current: 1, size: 10, total: 0 })

// 对话框
const showDialog = ref(false)
const editMode = ref(false)
const form = reactive({
  id: null,
  deviceCode: null,
  startTime: null,
  endTime: null,
  status: 0,
  description: ''
})

async function loadData() {
  loading.value = true
  try {
    const res = await getShutdownWindowList({
      current: pagination.current,
      size: pagination.size,
      deviceCode: query.deviceCode || undefined,
      status: query.status ?? undefined
    })
    tableData.value = res.records || []
    pagination.total = res.total || 0
  } catch (e) {
    console.error('加载停工窗口失败:', e)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.current = 1
  loadData()
}

function openCreateDialog() {
  editMode.value = false
  form.id = null
  form.deviceCode = null
  form.startTime = null
  form.endTime = null
  form.status = 0
  form.description = ''
  showDialog.value = true
}

function openEditDialog(row) {
  editMode.value = true
  form.id = row.id
  form.deviceCode = row.deviceCode
  form.startTime = row.startTime
  form.endTime = row.endTime
  form.status = row.status
  form.description = row.description
  showDialog.value = true
}

async function handleSubmit() {
  if (!form.deviceCode) {
    ElMessage.warning('请选择装置')
    return
  }
  submitting.value = true
  try {
    if (editMode.value) {
      await updateShutdownWindow(form.id, {
        startTime: form.startTime,
        endTime: form.endTime,
        status: form.status,
        description: form.description
      })
      ElMessage.success('更新成功')
    } else {
      await createShutdownWindow({
        deviceCode: form.deviceCode,
        startTime: form.startTime,
        endTime: form.endTime,
        description: form.description
      })
      ElMessage.success('创建成功，窗口编号已自动生成')
    }
    showDialog.value = false
    loadData()
  } catch (e) {
    console.error('保存失败:', e)
    ElMessage.error('保存失败，请重试')
  } finally {
    submitting.value = false
  }
}

async function handleClose(row) {
  try {
    await ElMessageBox.confirm(`确定要结束窗口【${row.windowNo}】吗？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await updateShutdownWindow(row.id, {
      startTime: row.startTime,
      endTime: row.endTime,
      status: 2,
      description: row.description
    })
    ElMessage.success('已结束')
    loadData()
  } catch (e) {
    if (e !== 'cancel') {
      console.error('结束窗口失败:', e)
      ElMessage.error('操作失败，请重试')
    }
  }
}

function statusTagType(status) {
  const map = { 0: 'info', 1: 'success', 2: 'warning' }
  return map[status] || 'info'
}

function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => {
  loadData()
})
</script>

<style lang="scss" scoped>
.search-bar {
  margin-bottom: 16px;
}
</style>
