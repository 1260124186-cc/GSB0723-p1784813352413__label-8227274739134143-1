/**
 * 用户管理API
 */
import request from '@/utils/request'

/**
 * 获取用户列表
 * @param {Object} params - 查询参数
 */
export function getUserList(params) {
  return request.get('/admin/user/list', { params })
}

/**
 * 设置用户层级
 * @param {number} id - 用户ID
 * @param {number} level - 层级(1-5)
 */
export function setUserLevel(id, level) {
  return request.put(`/admin/user/level/${id}`, null, { params: { level } })
}

/**
 * 设置用户状态
 * @param {number} id - 用户ID
 * @param {number} status - 状态(0禁用 1启用)
 */
export function setUserStatus(id, status) {
  return request.put(`/admin/user/status/${id}`, null, { params: { status } })
}
