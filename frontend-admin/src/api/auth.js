/**
 * 认证相关API
 */
import request from '@/utils/request'

/**
 * 管理员登录
 * @param {Object} data - { username, password }
 */
export function login(data) {
  return request.post('/admin/login', data)
}

/**
 * 获取当前管理员信息
 */
export function getAdminInfo() {
  return request.get('/admin/info')
}

/**
 * 退出登录
 */
export function logout() {
  return request.post('/admin/logout')
}
