<template>
  <!-- 用户管理页面 -->
  <div class="page-container">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item label="昵称">
          <el-input
            v-model="searchForm.nickname"
            placeholder="请输入昵称"
            clearable
            style="width: 160px"
          />
        </el-form-item>
        
        <el-form-item label="层级">
          <el-select
            v-model="searchForm.level"
            placeholder="全部层级"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="item in levelOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        
        <el-form-item label="状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部状态"
            clearable
            style="width: 100px"
          >
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>
    
    <!-- 数据表格 -->
    <div class="table-card">
      <el-table
        v-loading="loading"
        :data="tableData"
        stripe
        style="width: 100%"
      >
        <el-table-column prop="id" label="ID" width="80" />
        
        <el-table-column label="头像" width="80">
          <template #default="{ row }">
            <el-avatar :src="row.avatar" :size="40" icon="User" />
          </template>
        </el-table-column>
        
        <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
        
        <el-table-column prop="phone" label="手机号" min-width="130" />
        
        <el-table-column label="层级" min-width="160">
          <template #default="{ row }">
            <el-select
              :model-value="row.level"
              @change="(val) => handleLevelChange(row, val)"
              style="width: 140px"
            >
              <el-option
                v-for="item in levelOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </template>
        </el-table-column>
        
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              @change="(val) => handleStatusChange(row, val)"
            />
          </template>
        </el-table-column>
        
        <el-table-column prop="createTime" label="注册时间" min-width="160">
          <template #default="{ row }">
            {{ formatDate(row.createTime) }}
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
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUserList, setUserLevel, setUserStatus } from '@/api/user'
import dayjs from 'dayjs'

// 加载状态
const loading = ref(false)

// 搜索表单
const searchForm = reactive({
  nickname: '',
  level: null,
  status: null
})

// 层级选项
const levelOptions = [
  { label: '1级-巡检员', value: 1 },
  { label: '2级-班组长', value: 2 },
  { label: '3级-车间主任', value: 3 },
  { label: '4级-安全部门', value: 4 },
  { label: '5级-厂级领导', value: 5 }
]

// 表格数据
const tableData = ref([])

// 分页
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0
})

// 加载数据
async function loadData() {
  loading.value = true
  
  try {
    const params = {
      current: pagination.current,
      size: pagination.size,
      nickname: searchForm.nickname || undefined,
      level: searchForm.level ?? undefined,
      status: searchForm.status ?? undefined
    }
    
    const res = await getUserList(params)
    tableData.value = res.records
    pagination.total = res.total
  } catch (error) {
    console.error('加载数据失败:', error)
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  pagination.current = 1
  loadData()
}

// 重置
function handleReset() {
  searchForm.nickname = ''
  searchForm.level = null
  searchForm.status = null
  pagination.current = 1
  loadData()
}

// 修改层级
async function handleLevelChange(row, level) {
  try {
    await ElMessageBox.confirm(
      `确定将用户"${row.nickname}"的层级修改为${level}级吗?`,
      '提示',
      { type: 'warning' }
    )
    
    await setUserLevel(row.id, level)
    ElMessage.success('修改成功')
    row.level = level
  } catch (error) {
    if (error !== 'cancel') {
      console.error('修改层级失败:', error)
    }
  }
}

// 修改状态
async function handleStatusChange(row, enabled) {
  const status = enabled ? 1 : 0
  const statusText = enabled ? '启用' : '禁用'
  
  try {
    await ElMessageBox.confirm(
      `确定${statusText}用户"${row.nickname}"吗?`,
      '提示',
      { type: 'warning' }
    )
    
    await setUserStatus(row.id, status)
    ElMessage.success('修改成功')
    row.status = status
  } catch (error) {
    if (error !== 'cancel') {
      console.error('修改状态失败:', error)
    }
  }
}

// 格式化日期
function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm') : '-'
}

onMounted(() => {
  loadData()
})
</script>

<style lang="scss" scoped>
.search-form {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
</style>
