/**
 * 微信小程序请求封装
 * 统一处理请求、响应、错误、Token等
 */

// 获取全局应用实例
const app = getApp()

// 错误码映射表
const errorMessages = {
  10001: '系统繁忙，请稍后重试',
  10002: '参数错误',
  10003: '缺少必要参数',
  10004: '文件上传失败',
  10005: '文件类型不支持',
  10006: '文件大小超出限制',
  10007: '数据不存在',
  20001: '登录已过期，请重新登录',
  20002: '登录凭证无效',
  20003: '登录已过期，请重新登录',
  20004: '无权限访问',
  30001: '隐患不存在',
  30002: '隐患状态不允许此操作',
  30003: '隐患已推送，无法重复推送',
  30004: '已达到最高推送层级',
  30005: '请先指派整改人',
  30006: '当前状态不能提交整改',
  30007: '当前状态不能复查',
  30008: '当前状态不能验收',
  30101: '用户不存在',
  30102: '用户层级错误',
  30103: '用户无权限执行此操作',
  40001: 'AI服务调用失败',
  40002: 'AI分析失败，请重试'
}

// 是否正在登录
let isLoggingIn = false
// 登录后的回调队列
let loginCallbacks = []

// ==================== 上传队列管理 ====================
// 上传队列（微信开发工具限制并发数为1）
let uploadQueue = []
let isUploading = false
let currentUploadTask = null
let uploadTimeout = null

/**
 * 将上传任务加入队列并执行
 */
function enqueueUpload(uploadFn) {
  return new Promise((resolve, reject) => {
    console.log('[上传队列] 加入队列, 当前队列长度:', uploadQueue.length, '正在上传:', isUploading)
    uploadQueue.push({ uploadFn, resolve, reject })
    processUploadQueue()
  })
}

/**
 * 处理上传队列
 */
function processUploadQueue() {
  if (isUploading || uploadQueue.length === 0) {
    console.log('[上传队列] 跳过处理, isUploading:', isUploading, '队列长度:', uploadQueue.length)
    return
  }
  
  isUploading = true
  const { uploadFn, resolve, reject } = uploadQueue.shift()
  console.log('[上传队列] 开始处理任务, 剩余队列:', uploadQueue.length)
  
  // 设置超时保护（60秒）
  uploadTimeout = setTimeout(() => {
    console.log('[上传队列] 上传超时，强制释放锁')
    if (currentUploadTask) {
      currentUploadTask.abort()
      currentUploadTask = null
    }
    isUploading = false
    reject(new Error('上传超时'))
    processUploadQueue()
  }, 60000)
  
  uploadFn()
    .then(result => {
      clearTimeout(uploadTimeout)
      resolve(result)
      isUploading = false
      currentUploadTask = null
      console.log('[上传队列] 任务完成，等待500ms处理下一个')
      // 延迟处理下一个，避免并发问题
      setTimeout(() => processUploadQueue(), 500)
    })
    .catch(err => {
      clearTimeout(uploadTimeout)
      reject(err)
      isUploading = false
      currentUploadTask = null
      console.log('[上传队列] 任务失败，等待500ms处理下一个')
      setTimeout(() => processUploadQueue(), 500)
    })
}

/**
 * 重置上传队列（用于错误恢复）
 */
function resetUploadQueue() {
  console.log('[上传队列] 重置队列')
  if (currentUploadTask) {
    currentUploadTask.abort()
    currentUploadTask = null
  }
  if (uploadTimeout) {
    clearTimeout(uploadTimeout)
    uploadTimeout = null
  }
  isUploading = false
  // 拒绝所有等待中的任务
  while (uploadQueue.length > 0) {
    const { reject } = uploadQueue.shift()
    reject(new Error('上传队列已重置'))
  }
}

/**
 * 基础请求方法
 * @param {Object} options 请求配置
 * @returns {Promise} 请求Promise
 */
function request(options) {
  return new Promise((resolve, reject) => {
    // 显示加载提示
    if (options.loading !== false) {
      wx.showLoading({
        title: options.loadingText || '加载中...',
        mask: true
      })
    }
    
    // 构建完整URL
    const url = options.url.startsWith('http') 
      ? options.url 
      : app.globalData.baseUrl + options.url
    
    // 构建请求头
    const header = {
      'Content-Type': 'application/json',
      ...options.header
    }
    
    // 添加Token
    const token = app.globalData.token
    if (token) {
      header['Authorization'] = `Bearer ${token}`
    }
    
    // 发起请求
    wx.request({
      url,
      method: options.method || 'GET',
      data: options.data,
      header,
      timeout: options.timeout || 30000,
      success: (res) => {
        // 隐藏加载提示
        if (options.loading !== false) {
          wx.hideLoading()
        }
        
        // HTTP状态码检查
        if (res.statusCode !== 200) {
          handleHttpError(res.statusCode, reject)
          return
        }
        
        // 业务状态码检查
        const result = res.data
        const code = result.code
        
        // 成功
        if (code === 200) {
          resolve(result.data)
          return
        }
        
        // Token过期
        if (code === 20001 || code === 20002 || code === 20003) {
          handleUnauthorized(options, resolve, reject)
          return
        }
        
        // 其他业务错误
        const errorMsg = errorMessages[code] || result.message || '操作失败'
        
        if (options.showError !== false) {
          wx.showToast({
            title: errorMsg,
            icon: 'none',
            duration: 2000
          })
        }
        
        reject(new Error(errorMsg))
      },
      fail: (err) => {
        // 隐藏加载提示
        if (options.loading !== false) {
          wx.hideLoading()
        }
        
        console.error('请求失败:', err)
        
        let errorMsg = '网络错误，请检查网络连接'
        if (err.errMsg && err.errMsg.includes('timeout')) {
          errorMsg = '请求超时，请稍后重试'
        }
        
        if (options.showError !== false) {
          wx.showToast({
            title: errorMsg,
            icon: 'none',
            duration: 2000
          })
        }
        
        reject(new Error(errorMsg))
      }
    })
  })
}

/**
 * 处理HTTP错误
 */
function handleHttpError(statusCode, reject) {
  let errorMsg = '请求失败'
  
  switch (statusCode) {
    case 400:
      errorMsg = '请求参数错误'
      break
    case 401:
      errorMsg = '未授权，请重新登录'
      // 清空登录状态
      app.globalData.token = ''
      app.globalData.userInfo = null
      wx.removeStorageSync('token')
      wx.removeStorageSync('userInfo')
      break
    case 403:
      errorMsg = '没有权限访问'
      break
    case 404:
      errorMsg = '请求的资源不存在'
      break
    case 500:
      errorMsg = '服务器内部错误'
      break
    case 502:
      errorMsg = '网关错误'
      break
    case 503:
      errorMsg = '服务暂时不可用'
      break
    case 504:
      errorMsg = '网关超时'
      break
    default:
      errorMsg = `请求失败 (${statusCode})`
  }
  
  wx.showToast({
    title: errorMsg,
    icon: 'none',
    duration: 2000
  })
  
  reject(new Error(errorMsg))
}

/**
 * 处理未授权（Token过期）
 */
function handleUnauthorized(originalOptions, resolve, reject) {
  // 清空登录状态
  app.globalData.token = ''
  app.globalData.userInfo = null
  wx.removeStorageSync('token')
  wx.removeStorageSync('userInfo')
  
  // 如果正在登录，将请求加入队列
  if (isLoggingIn) {
    loginCallbacks.push({ options: originalOptions, resolve, reject })
    return
  }
  
  isLoggingIn = true
  
  // 弹出确认框询问用户是否重新登录
  wx.showModal({
    title: '提示',
    content: '登录已过期，是否重新登录？',
    confirmText: '重新登录',
    cancelText: '取消',
    success: (res) => {
      if (res.confirm) {
        // 用户确认重新登录
        wx.showLoading({ title: '登录中...', mask: true })
        app.login().then(() => {
          wx.hideLoading()
          isLoggingIn = false
          
          // 重试原始请求
          request(originalOptions).then(resolve).catch(reject)
          
          // 重试队列中的请求
          loginCallbacks.forEach(({ options, resolve: res, reject: rej }) => {
            request(options).then(res).catch(rej)
          })
          loginCallbacks = []
        }).catch((err) => {
          wx.hideLoading()
          isLoggingIn = false
          loginCallbacks = []
          
          wx.showToast({
            title: '登录失败',
            icon: 'none'
          })
          
          reject(err)
        })
      } else {
        // 用户取消登录
        isLoggingIn = false
        loginCallbacks = []
        reject(new Error('用户取消登录'))
      }
    },
    fail: () => {
      isLoggingIn = false
      loginCallbacks = []
      reject(new Error('登录已过期'))
    }
  })
}

/**
 * GET 请求
 */
function get(url, data, options = {}) {
  return request({
    url,
    method: 'GET',
    data,
    ...options
  })
}

/**
 * POST 请求
 */
function post(url, data, options = {}) {
  return request({
    url,
    method: 'POST',
    data,
    ...options
  })
}

/**
 * PUT 请求
 */
function put(url, data, options = {}) {
  return request({
    url,
    method: 'PUT',
    data,
    ...options
  })
}

/**
 * DELETE 请求
 */
function del(url, data, options = {}) {
  return request({
    url,
    method: 'DELETE',
    data,
    ...options
  })
}

/**
 * 文件上传（使用队列，避免并发限制）
 * @param {string} url 上传地址
 * @param {string} filePath 文件路径
 * @param {Object} options 其他选项
 * @returns {Promise} 上传Promise
 */
function uploadFile(url, filePath, options = {}) {
  // 将上传任务加入队列
  return enqueueUpload(() => doUploadFile(url, filePath, options))
}

/**
 * 实际执行文件上传
 */
function doUploadFile(url, filePath, options = {}) {
  const maxRetries = options.maxRetries || 5
  const baseRetryDelay = options.retryDelay || 3000
  
  return new Promise((resolve, reject) => {
    let retryCount = 0
    
    const doUpload = () => {
      // 构建完整URL
      const fullUrl = url.startsWith('http') 
        ? url 
        : app.globalData.baseUrl + url
      
      // 构建请求头
      const header = {
        ...options.header
      }
      
      // 添加Token
      const token = app.globalData.token
      if (token) {
        header['Authorization'] = `Bearer ${token}`
      }
      
      console.log('[上传文件] 开始上传:', filePath, '->', fullUrl, retryCount > 0 ? `(重试 ${retryCount})` : '')
      
      // 上传文件
      currentUploadTask = wx.uploadFile({
        url: fullUrl,
        filePath,
        name: options.name || 'file',
        header,
        formData: options.formData || {},
        success: (res) => {
          console.log('[上传文件] 上传成功, 响应:', res.data)
          currentUploadTask = null
          
          // 解析响应
          let result
          try {
            result = JSON.parse(res.data)
          } catch (e) {
            console.error('[上传文件] 响应解析失败:', e)
            reject(new Error('响应解析失败'))
            return
          }
          
          // 检查业务状态码
          if (result.code === 200) {
            resolve(result.data)
          } else {
            const errorMsg = errorMessages[result.code] || result.message || '上传失败'
            console.error('[上传文件] 业务错误:', errorMsg)
            reject(new Error(errorMsg))
          }
        },
        fail: (err) => {
          console.error('[上传文件] 上传失败:', err)
          currentUploadTask = null
          
          // 如果是并发限制错误，尝试重试
          if (err.errMsg && err.errMsg.includes('exceed max upload connection') && retryCount < maxRetries) {
            retryCount++
            // 使用指数退避策略
            const delay = baseRetryDelay * Math.pow(1.5, retryCount)
            console.log(`[上传文件] 并发限制，${Math.round(delay)}ms后重试 (${retryCount}/${maxRetries})`)
            setTimeout(doUpload, delay)
          } else {
            reject(new Error('上传失败: ' + (err.errMsg || '')))
          }
        }
      })
      
      // 监听上传进度
      if (options.onProgress && currentUploadTask) {
        currentUploadTask.onProgressUpdate((res) => {
          options.onProgress(res.progress, res.totalBytesSent, res.totalBytesExpectedToSend)
        })
      }
    }
    
    // 开始上传
    doUpload()
  })
}

// 导出
module.exports = {
  request,
  get,
  post,
  put,
  del,
  uploadFile,
  resetUploadQueue
}
