/**
 * 用户状态管理
 * 管理登录状态、token和管理员信息
 */
import { defineStore } from 'pinia'
import { ref } from 'vue'
import { login, getAdminInfo, logout } from '@/api/auth'
import router from '@/router'

export const useUserStore = defineStore('user', () => {
  // Token
  const token = ref(localStorage.getItem('admin_token') || '')
  
  // 管理员信息
  const adminInfo = ref(null)
  
  /**
   * 登录
   * @param {string} username 用户名
   * @param {string} password 密码
   */
  async function doLogin(username, password) {
    const res = await login({ username, password })
    token.value = res.token
    adminInfo.value = res.admin
    // 持久化token
    localStorage.setItem('admin_token', res.token)
  }
  
  /**
   * 获取管理员信息
   */
  async function fetchAdminInfo() {
    if (!token.value) return
    const res = await getAdminInfo()
    adminInfo.value = res
  }
  
  /**
   * 退出登录
   */
  async function doLogout() {
    try {
      await logout()
    } catch (e) {
      // 忽略错误
    }
    // 清除状态
    token.value = ''
    adminInfo.value = null
    localStorage.removeItem('admin_token')
    // 跳转到登录页
    router.push('/login')
  }
  
  return {
    token,
    adminInfo,
    doLogin,
    fetchAdminInfo,
    doLogout
  }
})
