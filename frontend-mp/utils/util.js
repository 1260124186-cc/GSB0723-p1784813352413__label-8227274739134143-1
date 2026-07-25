/**
 * 通用工具函数
 * 提供日期格式化、状态转换、弹窗封装等通用功能
 *
 * @author hazard-inspection
 * @version 1.0.0
 */

/**
 * 日期格式化
 *
 * @param {Date|string|number} date 日期对象、日期字符串或时间戳
 * @param {string} format 格式模板，支持：yyyy、MM、dd、HH、mm、ss
 * @returns {string} 格式化后的日期字符串
 *
 * @example
 * formatDate(new Date(), 'yyyy-MM-dd HH:mm:ss') // '2024-02-04 12:30:00'
 * formatDate('2024-02-04', 'yyyy年MM月dd日') // '2024年02月04日'
 */
function formatDate(date, format = 'yyyy-MM-dd HH:mm:ss') {
  if (!date) return ''

  // 转换为Date对象
  if (typeof date === 'string') {
    // 处理iOS兼容性问题
    date = date.replace(/-/g, '/')
    date = new Date(date)
  } else if (typeof date === 'number') {
    date = new Date(date)
  }

  if (!(date instanceof Date) || isNaN(date.getTime())) {
    return ''
  }

  const map = {
    'yyyy': date.getFullYear(),
    'MM': padZero(date.getMonth() + 1),
    'dd': padZero(date.getDate()),
    'HH': padZero(date.getHours()),
    'mm': padZero(date.getMinutes()),
    'ss': padZero(date.getSeconds())
  }

  let result = format
  for (const key in map) {
    result = result.replace(key, map[key])
  }

  return result
}

/**
 * 数字补零
 * @param {number} num 数字
 * @returns {string} 补零后的字符串
 */
function padZero(num) {
  return num < 10 ? '0' + num : String(num)
}

/**
 * 相对时间格式化
 *
 * @param {Date|string|number} date 日期
 * @returns {string} 相对时间描述
 *
 * @example
 * formatRelativeTime(Date.now() - 60000) // '1分钟前'
 * formatRelativeTime(Date.now() - 3600000) // '1小时前'
 */
function formatRelativeTime(date) {
  if (!date) return ''

  const timestamp = date instanceof Date ? date.getTime() : new Date(date).getTime()
  const now = Date.now()
  const diff = now - timestamp

  if (diff < 0) {
    return '刚刚'
  }

  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  const month = 30 * day
  const year = 365 * day

  if (diff < minute) {
    return '刚刚'
  } else if (diff < hour) {
    return Math.floor(diff / minute) + '分钟前'
  } else if (diff < day) {
    return Math.floor(diff / hour) + '小时前'
  } else if (diff < month) {
    return Math.floor(diff / day) + '天前'
  } else if (diff < year) {
    return Math.floor(diff / month) + '个月前'
  } else {
    return Math.floor(diff / year) + '年前'
  }
}

// ==================== 隐患状态相关 ====================

/**
 * 隐患状态枚举
 */
const HazardStatus = {
  PENDING: 0,      // 待处理
  PUSHED: 1,       // 已推送
  RECTIFYING: 2,   // 整改中
  REVIEWING: 3,    // 待复查
  ACCEPTING: 4,    // 待验收
  CLOSED: 5,       // 已闭环
  RECHECKING: 7    // 待复核(停工高风险)
}

/**
 * 获取状态文本
 *
 * @param {number} status 状态码
 * @returns {string} 状态文本
 */
function getStatusText(status) {
  const map = {
    [HazardStatus.PENDING]: '待处理',
    [HazardStatus.PUSHED]: '已推送',
    [HazardStatus.RECTIFYING]: '整改中',
    [HazardStatus.REVIEWING]: '待复查',
    [HazardStatus.ACCEPTING]: '待验收',
    [HazardStatus.CLOSED]: '已闭环',
    [HazardStatus.RECHECKING]: '待复核'
  }
  return map[status] || '未知'
}

/**
 * 获取状态样式类名
 *
 * @param {number} status 状态码
 * @returns {string} 样式类名
 */
function getStatusClass(status) {
  const map = {
    [HazardStatus.PENDING]: 'status-pending',
    [HazardStatus.PUSHED]: 'status-pushed',
    [HazardStatus.RECTIFYING]: 'status-rectifying',
    [HazardStatus.REVIEWING]: 'status-reviewing',
    [HazardStatus.ACCEPTING]: 'status-accepting',
    [HazardStatus.CLOSED]: 'status-closed',
    [HazardStatus.RECHECKING]: 'status-rechecking'
  }
  return map[status] || 'status-unknown'
}

/**
 * 获取状态颜色
 *
 * @param {number} status 状态码
 * @returns {string} 颜色值
 */
function getStatusColor(status) {
  const map = {
    [HazardStatus.PENDING]: '#ff9800',    // 橙色
    [HazardStatus.PUSHED]: '#2196f3',     // 蓝色
    [HazardStatus.RECTIFYING]: '#9c27b0', // 紫色
    [HazardStatus.REVIEWING]: '#00bcd4',  // 青色
    [HazardStatus.ACCEPTING]: '#4caf50',  // 绿色
    [HazardStatus.CLOSED]: '#9e9e9e',     // 灰色
    [HazardStatus.RECHECKING]: '#c41d7f'  // 品红
  }
  return map[status] || '#999999'
}

/**
 * 判断是否为终态
 *
 * @param {number} status 状态码
 * @returns {boolean} 是否为终态
 */
function isFinalStatus(status) {
  return status === HazardStatus.CLOSED
}

// ==================== 用户层级相关 ====================

/**
 * 用户层级枚举
 */
const UserLevel = {
  LEVEL_1: 1,  // 一线员工
  LEVEL_2: 2,  // 班组长
  LEVEL_3: 3,  // 车间主任
  LEVEL_4: 4,  // 安全主管
  LEVEL_5: 5   // 厂长/经理
}

/**
 * 获取层级文本
 *
 * @param {number} level 层级
 * @returns {string} 层级文本
 */
function getLevelText(level) {
  const map = {
    [UserLevel.LEVEL_1]: '一线员工',
    [UserLevel.LEVEL_2]: '班组长',
    [UserLevel.LEVEL_3]: '车间主任',
    [UserLevel.LEVEL_4]: '安全主管',
    [UserLevel.LEVEL_5]: '厂长/经理'
  }
  return map[level] || `${level}级`
}

/**
 * 获取层级简称
 *
 * @param {number} level 层级
 * @returns {string} 层级简称
 */
function getLevelShortText(level) {
  return `${level}级`
}

// ==================== 弹窗封装 ====================

/**
 * 检查登录状态，未登录则提示并可选择登录
 *
 * @param {Object} options 配置选项
 * @param {string} options.tip 提示文字
 * @param {boolean} options.autoLogin 是否自动跳转登录
 * @returns {Promise<boolean>} 是否已登录
 *
 * @example
 * const isLoggedIn = await checkLogin({ tip: '请先登录后再上报隐患' })
 * if (!isLoggedIn) return
 */
function checkLogin(options = {}) {
  const app = getApp()
  const { tip = '请先登录后再操作', autoLogin = false } = options

  return new Promise((resolve) => {
    // 检查是否有token和userInfo（已登录）
    // 必须同时有token和userInfo才认为已登录
    if (app.globalData.token && app.globalData.userInfo) {
      resolve(true)
      return
    }

    // 如果有token但没有userInfo，尝试从本地存储恢复
    if (app.globalData.token && !app.globalData.userInfo) {
      const storedUserInfo = wx.getStorageSync('userInfo')
      if (storedUserInfo) {
        app.globalData.userInfo = storedUserInfo
        resolve(true)
        return
      }
      // 有token但没有userInfo，说明token可能已过期，清空token
      app.globalData.token = ''
      wx.removeStorageSync('token')
    }

    // 未登录，弹出确认框
    wx.showModal({
      title: '提示',
      content: tip,
      confirmText: '登录',
      cancelText: '取消',
      success: (res) => {
        if (res.confirm) {
          wx.showLoading({ title: '登录中...', mask: true })
          app.login().then(() => {
            wx.hideLoading()
            wx.showToast({ title: '登录成功', icon: 'success' })
            resolve(true)
          }).catch(err => {
            wx.hideLoading()
            wx.showToast({
              title: typeof err === 'string' ? err : '登录失败',
              icon: 'none'
            })
            resolve(false)
          })
        } else {
          resolve(false)
        }
      },
      fail: () => {
        resolve(false)
      }
    })
  })
}

/**
 * 显示成功提示
 *
 * @param {string} title 提示文字
 * @param {number} duration 持续时间（毫秒）
 */
function showSuccess(title, duration = 2000) {
  wx.showToast({
    title,
    icon: 'success',
    duration
  })
}

/**
 * 显示错误提示
 *
 * @param {string} title 提示文字
 * @param {number} duration 持续时间（毫秒）
 */
function showError(title, duration = 2000) {
  wx.showToast({
    title,
    icon: 'none',
    duration
  })
}

/**
 * 显示带重试的错误提示
 *
 * @param {string} message 错误信息
 * @param {Function} retryFn 重试函数
 * @param {Object} options 配置选项
 * @returns {Promise<boolean>} 用户是否选择重试
 */
function showErrorWithRetry(message, retryFn, options = {}) {
  const { title = '操作失败', retryText = '重试', cancelText = '取消' } = options

  return new Promise((resolve) => {
    wx.showModal({
      title,
      content: message + '\n\n是否重试？',
      confirmText: retryText,
      cancelText,
      success: async (res) => {
        if (res.confirm && retryFn) {
          try {
            await retryFn()
            resolve(true)
          } catch (err) {
            resolve(false)
          }
        } else {
          resolve(false)
        }
      },
      fail: () => resolve(false)
    })
  })
}

/**
 * 解析错误信息，返回用户友好的提示
 *
 * @param {Error|string|Object} error 错误对象
 * @returns {string} 用户友好的错误信息
 */
function parseErrorMessage(error) {
  if (!error) return '操作失败，请重试'

  // 字符串错误
  if (typeof error === 'string') {
    return formatErrorMessage(error)
  }

  // Error对象
  if (error instanceof Error) {
    return formatErrorMessage(error.message)
  }

  // 对象类型（可能是API返回的错误）
  if (typeof error === 'object') {
    if (error.message) return formatErrorMessage(error.message)
    if (error.errMsg) return formatErrorMessage(error.errMsg)
    if (error.msg) return formatErrorMessage(error.msg)
  }

  return '操作失败，请重试'
}

/**
 * 格式化错误信息，使其更友好
 *
 * @param {string} message 原始错误信息
 * @returns {string} 格式化后的错误信息
 */
function formatErrorMessage(message) {
  if (!message) return '操作失败，请重试'

  // 网络相关错误
  if (message.includes('timeout') || message.includes('超时')) {
    return '网络超时，请检查网络后重试'
  }
  if (message.includes('network') || message.includes('网络')) {
    return '网络异常，请检查网络连接'
  }
  if (message.includes('fail') && message.includes('connect')) {
    return '无法连接服务器，请稍后重试'
  }

  // 上传相关错误
  if (message.includes('exceed max upload')) {
    return '上传繁忙，请稍后重试'
  }
  if (message.includes('file') && message.includes('size')) {
    return '文件过大，请压缩后重试'
  }
  if (message.includes('file') && message.includes('type')) {
    return '不支持的文件格式'
  }

  // 权限相关错误
  if (message.includes('permission') || message.includes('权限')) {
    return '您没有权限执行此操作'
  }
  if (message.includes('unauthorized') || message.includes('未授权')) {
    return '请先登录后再操作'
  }

  // 业务相关错误 - 直接返回
  if (message.includes('隐患') || message.includes('整改') ||
      message.includes('复查') || message.includes('验收') ||
      message.includes('推送') || message.includes('指派')) {
    return message
  }

  // 其他错误，截取合理长度
  if (message.length > 30) {
    return message.substring(0, 30) + '...'
  }

  return message
}

/**
 * 安全执行异步操作，带错误处理
 *
 * @param {Function} asyncFn 异步函数
 * @param {Object} options 配置选项
 * @returns {Promise<{success: boolean, data: any, error: Error}>}
 */
async function safeExecute(asyncFn, options = {}) {
  const {
    loadingText = '处理中...',
    showLoading: shouldShowLoading = true,
    showError: shouldShowError = true,
    retryOnError = false
  } = options

  if (shouldShowLoading) {
    wx.showLoading({ title: loadingText, mask: true })
  }

  try {
    const data = await asyncFn()
    if (shouldShowLoading) {
      wx.hideLoading()
    }
    return { success: true, data, error: null }
  } catch (error) {
    if (shouldShowLoading) {
      wx.hideLoading()
    }

    const errorMsg = parseErrorMessage(error)

    if (retryOnError) {
      const retried = await showErrorWithRetry(errorMsg, asyncFn)
      if (retried) {
        return { success: true, data: null, error: null }
      }
    } else if (shouldShowError) {
      showError(errorMsg)
    }

    return { success: false, data: null, error }
  }
}

/**
 * 带重试的异步操作
 *
 * @param {Function} asyncFn 异步函数
 * @param {number} maxRetries 最大重试次数
 * @param {number} delay 重试延迟（毫秒）
 * @returns {Promise<any>}
 */
async function retryAsync(asyncFn, maxRetries = 3, delay = 1000) {
  let lastError

  for (let i = 0; i <= maxRetries; i++) {
    try {
      return await asyncFn()
    } catch (error) {
      lastError = error
      console.log(`[重试] 第 ${i + 1} 次失败:`, error.message || error)

      if (i < maxRetries) {
        await new Promise(resolve => setTimeout(resolve, delay * (i + 1)))
      }
    }
  }

  throw lastError
}

/**
 * 显示加载中
 *
 * @param {string} title 提示文字
 * @param {boolean} mask 是否显示遮罩
 */
function showLoading(title = '加载中...', mask = true) {
  wx.showLoading({
    title,
    mask
  })
}

/**
 * 隐藏加载中
 */
function hideLoading() {
  wx.hideLoading()
}

/**
 * 显示确认弹窗
 *
 * @param {string} content 内容
 * @param {string} title 标题
 * @param {Object} options 其他选项
 * @returns {Promise<boolean>} 用户是否点击确认
 *
 * @example
 * const confirmed = await showConfirm('确定删除吗？')
 * if (confirmed) {
 *   // 执行删除
 * }
 */
function showConfirm(content, title = '提示', options = {}) {
  return new Promise((resolve) => {
    wx.showModal({
      title,
      content,
      confirmText: options.confirmText || '确定',
      cancelText: options.cancelText || '取消',
      confirmColor: options.confirmColor || '#1890ff',
      cancelColor: options.cancelColor || '#666666',
      success: (res) => {
        resolve(res.confirm)
      },
      fail: () => {
        resolve(false)
      }
    })
  })
}

/**
 * 显示单按钮弹窗
 *
 * @param {string} content 内容
 * @param {string} title 标题
 * @returns {Promise<void>}
 */
function showAlert(content, title = '提示') {
  return new Promise((resolve) => {
    wx.showModal({
      title,
      content,
      showCancel: false,
      confirmText: '我知道了',
      success: () => {
        resolve()
      }
    })
  })
}

// ==================== 数据处理 ====================

/**
 * 深拷贝对象
 *
 * @param {any} obj 要拷贝的对象
 * @returns {any} 拷贝后的对象
 */
function deepClone(obj) {
  if (obj === null || typeof obj !== 'object') {
    return obj
  }

  if (obj instanceof Date) {
    return new Date(obj.getTime())
  }

  if (Array.isArray(obj)) {
    return obj.map(item => deepClone(item))
  }

  const cloned = {}
  for (const key in obj) {
    if (obj.hasOwnProperty(key)) {
      cloned[key] = deepClone(obj[key])
    }
  }
  return cloned
}

/**
 * 防抖函数
 *
 * @param {Function} fn 要执行的函数
 * @param {number} delay 延迟时间（毫秒）
 * @returns {Function} 防抖后的函数
 */
function debounce(fn, delay = 300) {
  let timer = null
  return function(...args) {
    if (timer) {
      clearTimeout(timer)
    }
    timer = setTimeout(() => {
      fn.apply(this, args)
      timer = null
    }, delay)
  }
}

/**
 * 节流函数
 *
 * @param {Function} fn 要执行的函数
 * @param {number} interval 间隔时间（毫秒）
 * @returns {Function} 节流后的函数
 */
function throttle(fn, interval = 300) {
  let lastTime = 0
  return function(...args) {
    const now = Date.now()
    if (now - lastTime >= interval) {
      fn.apply(this, args)
      lastTime = now
    }
  }
}

/**
 * 生成UUID
 *
 * @returns {string} UUID字符串
 */
function generateUUID() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function(c) {
    const r = Math.random() * 16 | 0
    const v = c === 'x' ? r : (r & 0x3 | 0x8)
    return v.toString(16)
  })
}

/**
 * 文件大小格式化
 *
 * @param {number} bytes 字节数
 * @returns {string} 格式化后的大小
 */
function formatFileSize(bytes) {
  if (bytes === 0) return '0 B'

  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))

  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i]
}

// 导出
module.exports = {
  // 日期处理
  formatDate,
  formatRelativeTime,

  // 状态相关
  HazardStatus,
  getStatusText,
  getStatusClass,
  getStatusColor,
  isFinalStatus,

  // 层级相关
  UserLevel,
  getLevelText,
  getLevelShortText,

  // 弹窗
  checkLogin,
  showSuccess,
  showError,
  showErrorWithRetry,
  showLoading,
  hideLoading,
  showConfirm,
  showAlert,

  // 错误处理
  parseErrorMessage,
  formatErrorMessage,
  safeExecute,
  retryAsync,

  // 数据处理
  deepClone,
  debounce,
  throttle,
  generateUUID,
  formatFileSize
}
