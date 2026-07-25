/**
 * Axios 请求封装
 * 统一处理请求拦截、响应拦截、错误处理
 */
import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'

// 创建 axios 实例
const service = axios.create({
  // 基础URL，开发环境走代理，生产环境使用实际地址
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  // 请求超时时间
  timeout: 30000,
  // 跨域请求时携带cookie
  withCredentials: false,
  // 请求头
  headers: {
    'Content-Type': 'application/json;charset=UTF-8'
  }
})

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
  20005: '用户名或密码错误',
  20006: '账号已被禁用',
  30001: '隐患不存在',
  30002: '隐患状态不允许此操作',
  40001: 'AI服务调用失败',
  40002: 'AI分析失败，请重试'
}

// 是否正在刷新Token
let isRefreshing = false
// 重试队列
let retryRequests = []

/**
 * 请求拦截器
 */
service.interceptors.request.use(
  (config) => {
    // 获取Token
    const userStore = useUserStore()
    const token = userStore.token
    
    // 添加Token到请求头
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`
    }
    
    // 添加请求时间戳（防止缓存）
    if (config.method === 'get') {
      config.params = {
        ...config.params,
        _t: Date.now()
      }
    }
    
    return config
  },
  (error) => {
    console.error('请求错误:', error)
    return Promise.reject(error)
  }
)

/**
 * 响应拦截器
 */
service.interceptors.response.use(
  (response) => {
    const res = response.data
    
    // 如果是文件下载，直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    
    // 处理业务状态码
    const code = res.code
    
    // 成功
    if (code === 200) {
      return res.data
    }
    
    // Token过期或无效
    if (code === 20001 || code === 20002 || code === 20003) {
      handleUnauthorized()
      return Promise.reject(new Error(res.message || '登录已过期'))
    }
    
    // 无权限
    if (code === 20004) {
      ElMessage.error('您没有权限执行此操作')
      return Promise.reject(new Error(res.message || '无权限'))
    }
    
    // 其他业务错误
    const errorMsg = errorMessages[code] || res.message || '操作失败'
    ElMessage.error(errorMsg)
    return Promise.reject(new Error(errorMsg))
  },
  (error) => {
    console.error('响应错误:', error)
    
    // 处理HTTP错误
    if (error.response) {
      const status = error.response.status
      
      switch (status) {
        case 400:
          ElMessage.error('请求参数错误')
          break
        case 401:
          handleUnauthorized()
          break
        case 403:
          ElMessage.error('没有权限访问')
          break
        case 404:
          ElMessage.error('请求的资源不存在')
          break
        case 500:
          ElMessage.error('服务器内部错误')
          break
        case 502:
          ElMessage.error('网关错误')
          break
        case 503:
          ElMessage.error('服务暂时不可用')
          break
        case 504:
          ElMessage.error('网关超时')
          break
        default:
          ElMessage.error(`请求失败 (${status})`)
      }
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查网络连接')
    } else if (error.message === 'Network Error') {
      ElMessage.error('网络错误，请检查网络连接')
    } else {
      ElMessage.error('请求失败，请稍后重试')
    }
    
    return Promise.reject(error)
  }
)

/**
 * 处理未授权（Token过期）
 */
function handleUnauthorized() {
  const userStore = useUserStore()
  
  // 避免重复处理
  if (isRefreshing) return
  isRefreshing = true
  
  // 清除登录状态
  userStore.token = ''
  userStore.adminInfo = null
  localStorage.removeItem('admin_token')
  
  // 直接跳转到登录页面
  ElMessage.warning('登录已过期，请重新登录')
  
  setTimeout(() => {
    isRefreshing = false
    window.location.href = '/login'
  }, 500)
}

/**
 * 通用请求方法
 */
export function request(config) {
  return service(config)
}

/**
 * GET 请求
 */
export function get(url, params, config = {}) {
  return service({
    method: 'get',
    url,
    params,
    ...config
  })
}

/**
 * POST 请求
 */
export function post(url, data, config = {}) {
  return service({
    method: 'post',
    url,
    data,
    ...config
  })
}

/**
 * PUT 请求
 */
export function put(url, data, config = {}) {
  return service({
    method: 'put',
    url,
    data,
    ...config
  })
}

/**
 * DELETE 请求
 */
export function del(url, params, config = {}) {
  return service({
    method: 'delete',
    url,
    params,
    ...config
  })
}

/**
 * 文件上传
 */
export function upload(url, file, onProgress) {
  const formData = new FormData()
  formData.append('file', file)
  
  return service({
    method: 'post',
    url,
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data'
    },
    onUploadProgress: (progressEvent) => {
      if (onProgress && progressEvent.total) {
        const percent = Math.round((progressEvent.loaded * 100) / progressEvent.total)
        onProgress(percent)
      }
    }
  })
}

/**
 * 文件下载
 */
export function download(url, params, filename) {
  return service({
    method: 'get',
    url,
    params,
    responseType: 'blob'
  }).then((response) => {
    // 创建下载链接
    const blob = new Blob([response.data])
    const downloadUrl = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = downloadUrl
    link.download = filename || getFilenameFromResponse(response)
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(downloadUrl)
  })
}

/**
 * 从响应头获取文件名
 */
function getFilenameFromResponse(response) {
  const disposition = response.headers['content-disposition']
  if (disposition) {
    const matches = disposition.match(/filename[^;=\n]*=((['"]).*?\2|[^;\n]*)/)
    if (matches && matches[1]) {
      return decodeURIComponent(matches[1].replace(/['"]/g, ''))
    }
  }
  return 'download'
}

export default service
