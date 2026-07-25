/**
 * 隐患管理API
 */
import request from '@/utils/request'

/**
 * 获取隐患列表
 * @param {Object} params - 查询参数(支持停工窗口维度筛选)
 * @param {number} [params.current]
 * @param {number} [params.size]
 * @param {number} [params.status]
 * @param {string} [params.keyword]
 * @param {string} [params.windowNo]
 * @param {string} [params.deviceCode]
 * @param {string} [params.areaLevel]
 * @param {number} [params.keyTrack]
 * @param {number} [params.overdue]
 * @param {number} [params.highRisk]
 * @param {string} [params.shutdownCategory]
 * @param {number} [params.shutdownOnly]
 */
export function getHazardList(params) {
  return request.get('/admin/hazard/list', { params })
}

/**
 * 获取隐患详情
 */
export function getHazardDetail(id) {
  return request.get(`/admin/hazard/detail/${id}`)
}

/**
 * 获取常规统计数据
 */
export function getStatistics() {
  return request.get('/admin/hazard/statistics')
}

/**
 * 获取停工窗口维度统计
 * @param {string} [windowNo] 窗口编号(空则汇总)
 */
export function getShutdownStatistics(windowNo) {
  return request.get('/admin/hazard/shutdown-statistics', {
    params: windowNo ? { windowNo } : {}
  })
}

/**
 * 导出Excel
 */
export function exportHazards(params) {
  return request.get('/admin/hazard/export', {
    params,
    responseType: 'blob'
  })
}

/**
 * 数据统计大屏数据
 */
export function getDashboardStatistics() {
  return request.get('/admin/hazard/dashboard')
}

/**
 * 批量导出Excel
 */
export function batchExportHazards(hazardIds) {
  return request.post('/admin/hazard/batch-export',
    { hazardIds },
    { responseType: 'blob' }
  )
}

/**
 * 批量指派整改人
 */
export function batchAssignHazards(hazardIds, assigneeId) {
  return request.post('/admin/hazard/batch-assign', { hazardIds, assigneeId })
}

/**
 * 提交审批
 */
export function submitApproval(hazardId) {
  return request.post('/admin/hazard/submit-approval', { hazardId })
}

/**
 * 审批
 */
export function approveHazard(hazardId, passed, remark) {
  return request.post('/admin/hazard/approve', { hazardId, passed, remark })
}

/**
 * 获取审批记录
 */
export function getApprovalRecords(hazardId) {
  return request.get(`/admin/hazard/approval-records/${hazardId}`)
}

/**
 * 高风险复核(后台)
 * @param {number} hazardId
 * @param {boolean} passed
 * @param {string} remark
 */
export function recheckHazard(hazardId, passed, remark) {
  return request.post('/admin/hazard/recheck', { hazardId, passed, remark })
}
