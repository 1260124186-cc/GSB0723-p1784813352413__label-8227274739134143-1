/**
 * 停工窗口管理API
 */
import request from '@/utils/request'

/**
 * 创建停工窗口(系统生成窗口编号)
 * @param {Object} data - { deviceCode, startTime, endTime, description }
 */
export function createShutdownWindow(data) {
  return request.post('/admin/shutdown-window/create', data)
}

/**
 * 更新停工窗口(启停/信息)
 * @param {number} id - 窗口ID
 * @param {Object} data - 窗口信息
 */
export function updateShutdownWindow(id, data) {
  return request.put(`/admin/shutdown-window/${id}`, data)
}

/**
 * 分页查询停工窗口列表
 * @param {Object} params - { current, size, deviceCode, status }
 */
export function getShutdownWindowList(params) {
  return request.get('/admin/shutdown-window/list', { params })
}

/**
 * 获取有效窗口列表(下拉选用)
 */
export function getActiveShutdownWindows() {
  return request.get('/admin/shutdown-window/active')
}
