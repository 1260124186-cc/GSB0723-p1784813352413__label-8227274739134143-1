/**
 * 隐患管理API
 */
import request from '@/utils/request'

/**
 * 获取隐患列表
 * @param {Object} params - 查询参数
 */
export function getHazardList(params) {
  return request.get('/admin/hazard/list', { params })
}

/**
 * 获取隐患详情
 * @param {number} id - 隐患ID
 */
export function getHazardDetail(id) {
  return request.get(`/admin/hazard/detail/${id}`)
}

/**
 * 获取统计数据
 */
export function getStatistics() {
  return request.get('/admin/hazard/statistics')
}

/**
 * 导出Excel
 * @param {Object} params - 查询参数
 */
export function exportHazards(params) {
  return request.get('/admin/hazard/export', {
    params,
    responseType: 'blob'
  })
}

// ==================== 新增API ====================

/**
 * 获取数据统计大屏数据
 */
export function getDashboardStatistics() {
  return request.get('/admin/hazard/dashboard')
}

/**
 * 批量导出Excel
 * @param {Array} hazardIds - 隐患ID列表
 */
export function batchExportHazards(hazardIds) {
  return request.post('/admin/hazard/batch-export',
    { hazardIds },
    { responseType: 'blob' }
  )
}

/**
 * 批量指派整改人
 * @param {Array} hazardIds - 隐患ID列表
 * @param {number} assigneeId - 整改人ID
 */
export function batchAssignHazards(hazardIds, assigneeId) {
  return request.post('/admin/hazard/batch-assign', {
    hazardIds,
    assigneeId
  })
}

/**
 * 提交审批
 * @param {number} hazardId - 隐患ID
 */
export function submitApproval(hazardId) {
  return request.post('/admin/hazard/submit-approval', { hazardId })
}

/**
 * 审批
 * @param {number} hazardId - 隐患ID
 * @param {boolean} passed - 是否通过
 * @param {string} remark - 备注
 */
export function approveHazard(hazardId, passed, remark) {
  return request.post('/admin/hazard/approve', {
    hazardId,
    passed,
    remark
  })
}

/**
 * 获取审批记录
 * @param {number} hazardId - 隐患ID
 */
export function getApprovalRecords(hazardId) {
  return request.get(`/admin/hazard/approval-records/${hazardId}`)
}
