import request from '@/utils/request'

export function getHazardList(params) {
  return request.get('/admin/hazard/list', { params })
}

export function getHazardDetail(id) {
  return request.get(`/admin/hazard/detail/${id}`)
}

export function getStatistics() {
  return request.get('/admin/hazard/statistics')
}

export function exportHazards(params) {
  return request.get('/admin/hazard/export', {
    params,
    responseType: 'blob'
  })
}

export function getDashboardStatistics() {
  return request.get('/admin/hazard/dashboard')
}

export function batchExportHazards(hazardIds) {
  return request.post('/admin/hazard/batch-export',
    { hazardIds },
    { responseType: 'blob' }
  )
}

export function batchAssignHazards(hazardIds, assigneeId) {
  return request.post('/admin/hazard/batch-assign', {
    hazardIds,
    assigneeId
  })
}

export function submitApproval(hazardId) {
  return request.post('/admin/hazard/submit-approval', { hazardId })
}

export function approveHazard(hazardId, passed, remark) {
  return request.post('/admin/hazard/approve', {
    hazardId,
    passed,
    remark
  })
}

export function getApprovalRecords(hazardId) {
  return request.get(`/admin/hazard/approval-records/${hazardId}`)
}

export function getShutdownWindows() {
  return request.get('/admin/hazard/shutdown-windows')
}

export function getActiveShutdownWindows() {
  return request.get('/admin/hazard/shutdown-windows/active')
}

export function createShutdownWindow(data) {
  return request.post('/admin/hazard/shutdown-windows/create', data)
}

export function closeShutdownWindow(id) {
  return request.post(`/admin/hazard/shutdown-windows/${id}/close`)
}

export function getShutdownStatistics(windowNo) {
  return request.get('/admin/hazard/shutdown-statistics', { params: { windowNo } })
}

export function getHazardTimeline(id) {
  return request.get(`/admin/hazard/${id}/timeline`)
}

export function refreshOverdue() {
  return request.post('/admin/hazard/refresh-overdue')
}

export function handleMergeDecision(data) {
  return request.post('/admin/hazard/merge-decision', data)
}

export function getMergeRequests(windowNo) {
  return request.get('/admin/hazard/merge-requests', { params: { windowNo } })
}
