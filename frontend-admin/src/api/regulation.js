/**
 * 法规管理API
 */
import request from '@/utils/request'

/**
 * 获取法规列表
 * @param {Object} params - 查询参数
 */
export function getRegulationList(params) {
  return request.get('/admin/regulation/list', { params })
}

/**
 * 新增法规
 * @param {Object} data - 法规信息
 */
export function addRegulation(data) {
  return request.post('/admin/regulation', data)
}

/**
 * 修改法规
 * @param {number} id - 法规ID
 * @param {Object} data - 法规信息
 */
export function updateRegulation(id, data) {
  return request.put(`/admin/regulation/${id}`, data)
}

/**
 * 删除法规
 * @param {number} id - 法规ID
 */
export function deleteRegulation(id) {
  return request.delete(`/admin/regulation/${id}`)
}
