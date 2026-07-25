<template>
  <!-- 操作日志页面 -->
  <div class="page-container">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true" :model="searchForm">
        <el-form-item label="模块">
          <el-select
            v-model="searchForm.module"
            placeholder="全部模块"
            clearable
            style="width: 140px"
          >
            <el-option label="用户管理" value="用户管理" />
            <el-option label="隐患管理" value="隐患管理" />
            <el-option label="法规管理" value="法规管理" />
          </el-select>
        </el-form-item>
        
        <el-form-item label="操作类型">
          <el-select
            v-model="searchForm.action"
            placeholder="全部类型"
            clearable
            style="width: 120px"
          >
            <el-option label="新增" value="新增" />
            <el-option label="修改" value="修改" />
            <el-option label="删除" value="删除" />
            <el-option label="导出" value="导出" />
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
        <el-table-column prop="userName" label="操作人" width="120" />
        <el-table-column prop="userType" label="用户类型" width="100">
          <template #default="{ row }">
            <el-tag :type="row.userType === 'ADMIN' ? '' : 'success'" size="small">
              {{ row.userType === 'ADMIN' ? '管理员' : '用户' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="module" label="操作模块" width="120" />
        <el-table-column prop="action" label="操作类型" width="100" />
        <el-table-column prop="content" label="操作内容" min-width="200" show-overflow-tooltip />
        <el-table-column prop="ip" label="IP地址" width="140" />
        <el-table-column prop="createTime" label="操作时间" width="160">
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
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="loadData"
        @current-change="loadData"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getLogList } from '@/api/log'
import dayjs from 'dayjs'

// 加载状态
const loading = ref(false)

// 搜索表单
const searchForm = reactive({
  module: '',
  action: ''
})

// 表格数据
const tableData = ref([])

// 分页
const pagination = reactive({
  current: 1,
  size: 20,
  total: 0
})

// 加载数据
async function loadData() {
  loading.value = true
  
  try {
    const params = {
      current: pagination.current,
      size: pagination.size,
      module: searchForm.module || undefined,
      action: searchForm.action || undefined
    }
    
    const res = await getLogList(params)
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
  searchForm.module = ''
  searchForm.action = ''
  pagination.current = 1
  loadData()
}

// 格式化日期
function formatDate(date) {
  return date ? dayjs(date).format('YYYY-MM-DD HH:mm:ss') : '-'
}

onMounted(() => {
  loadData()
})
</script>
