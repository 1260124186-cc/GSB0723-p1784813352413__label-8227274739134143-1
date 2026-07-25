/**
 * 日志管理API
 */
import request from '@/utils/request'

/**
 * 获取操作日志列表
 * @param {Object} params - 查询参数
 */
export function getLogList(params) {
  return request.get('/admin/log/list', { params })
}
