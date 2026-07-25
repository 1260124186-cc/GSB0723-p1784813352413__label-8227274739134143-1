/**
 * 订阅消息服务
 * 封装微信订阅消息的授权和管理逻辑
 * 
 * 使用说明：
 * 1. 在微信公众平台申请订阅消息模板
 * 2. 将模板ID配置到 TEMPLATE_IDS 中
 * 3. 在需要发送通知前调用 requestSubscribe() 请求授权
 * 
 * @author hazard-inspection
 * @version 1.0.0
 */

/**
 * 订阅消息模板ID配置
 * 需要在微信公众平台申请后填入实际的模板ID
 * 
 * 推荐申请以下类型的模板：
 * - 隐患通知：用于推送新隐患
 * - 整改提醒：用于提醒整改
 * - 处理结果：用于通知处理结果
 */
const TEMPLATE_IDS = {
  // 隐患通知模板（必需）
  // 模板内容示例：
  // 隐患编号：{{character_string1.DATA}}
  // 通知内容：{{thing2.DATA}}
  // 隐患描述：{{thing3.DATA}}
  // 提交时间：{{time4.DATA}}
  hazardNotify: '',  // 请填入实际的模板ID
  
  // 整改提醒模板（可选）
  rectifyRemind: '',
  
  // 处理结果模板（可选）
  resultNotify: ''
}

/**
 * 订阅消息授权状态缓存
 * 避免重复请求授权
 */
let subscribeStatus = {
  lastRequestTime: 0,
  authorized: false
}

/**
 * 请求订阅消息授权
 * 
 * 调用时机：
 * - 用户提交隐患前
 * - 用户执行推送操作前
 * - 首次进入小程序时（可选）
 * 
 * @param {Object} options 配置选项
 * @param {boolean} options.force 是否强制请求（忽略缓存）
 * @param {string[]} options.templateIds 要授权的模板ID数组
 * @returns {Promise<Object>} 授权结果
 */
function requestSubscribe(options = {}) {
  return new Promise((resolve, reject) => {
    const { force = false, templateIds } = options
    
    // 检查是否需要请求授权
    const now = Date.now()
    const cacheTime = 5 * 60 * 1000  // 5分钟缓存
    if (!force && subscribeStatus.authorized && (now - subscribeStatus.lastRequestTime < cacheTime)) {
      console.log('[订阅消息] 使用缓存的授权状态')
      resolve({ success: true, cached: true })
      return
    }
    
    // 获取要授权的模板ID
    let tmplIds = templateIds || getActiveTemplateIds()
    
    // 过滤空的模板ID
    tmplIds = tmplIds.filter(id => id && id.length > 0)
    
    if (tmplIds.length === 0) {
      console.warn('[订阅消息] 未配置模板ID，请在 services/subscribe.js 中配置')
      resolve({ success: false, reason: 'no_template' })
      return
    }
    
    // 请求订阅消息授权
    wx.requestSubscribeMessage({
      tmplIds: tmplIds,
      success: (res) => {
        console.log('[订阅消息] 授权结果:', res)
        
        // 解析授权结果
        const result = parseSubscribeResult(res, tmplIds)
        
        // 更新缓存状态
        subscribeStatus.lastRequestTime = now
        subscribeStatus.authorized = result.allAccepted
        
        resolve({
          success: true,
          ...result
        })
      },
      fail: (err) => {
        console.error('[订阅消息] 授权失败:', err)
        
        // 处理特殊错误
        if (err.errCode === 20004) {
          // 用户关闭了订阅消息
          resolve({
            success: false,
            reason: 'user_closed',
            message: '您已关闭订阅消息，可在小程序设置中重新开启'
          })
        } else if (err.errMsg && err.errMsg.includes('cancel')) {
          // 用户取消
          resolve({
            success: false,
            reason: 'user_cancel',
            message: '您取消了授权'
          })
        } else {
          reject(err)
        }
      }
    })
  })
}

/**
 * 获取已配置的模板ID列表
 * 
 * @returns {string[]} 模板ID数组
 */
function getActiveTemplateIds() {
  const ids = []
  for (const key in TEMPLATE_IDS) {
    if (TEMPLATE_IDS[key]) {
      ids.push(TEMPLATE_IDS[key])
    }
  }
  return ids
}

/**
 * 解析订阅授权结果
 * 
 * @param {Object} res 微信返回的结果
 * @param {string[]} tmplIds 请求的模板ID
 * @returns {Object} 解析后的结果
 */
function parseSubscribeResult(res, tmplIds) {
  const accepted = []
  const rejected = []
  const banned = []
  
  for (const tmplId of tmplIds) {
    const status = res[tmplId]
    if (status === 'accept') {
      accepted.push(tmplId)
    } else if (status === 'reject') {
      rejected.push(tmplId)
    } else if (status === 'ban') {
      banned.push(tmplId)
    }
  }
  
  return {
    allAccepted: accepted.length === tmplIds.length,
    accepted,
    rejected,
    banned,
    total: tmplIds.length,
    acceptedCount: accepted.length
  }
}

/**
 * 检查订阅消息设置状态
 * 引导用户开启订阅消息
 * 
 * @returns {Promise<boolean>} 是否已开启
 */
function checkSubscribeSetting() {
  return new Promise((resolve) => {
    wx.getSetting({
      withSubscriptions: true,
      success: (res) => {
        console.log('[订阅消息] 设置状态:', res)
        
        const subscriptionsSetting = res.subscriptionsSetting
        if (!subscriptionsSetting) {
          resolve(false)
          return
        }
        
        // 检查是否开启了订阅消息总开关
        if (subscriptionsSetting.mainSwitch === false) {
          // 提示用户开启
          wx.showModal({
            title: '开启通知',
            content: '您已关闭订阅消息，将无法收到隐患处理通知。是否前往设置开启？',
            confirmText: '去设置',
            success: (modalRes) => {
              if (modalRes.confirm) {
                wx.openSetting({
                  withSubscriptions: true
                })
              }
            }
          })
          resolve(false)
          return
        }
        
        resolve(true)
      },
      fail: () => {
        resolve(false)
      }
    })
  })
}

/**
 * 在操作前请求订阅授权
 * 封装了完整的授权流程，包括错误处理和用户提示
 * 
 * @param {string} actionName 操作名称（用于提示）
 * @returns {Promise<boolean>} 是否成功授权
 */
async function requestBeforeAction(actionName = '操作') {
  try {
    // 先检查设置
    const settingOk = await checkSubscribeSetting()
    if (!settingOk) {
      return false
    }
    
    // 请求授权
    const result = await requestSubscribe()
    
    if (result.success) {
      if (result.allAccepted) {
        console.log('[订阅消息] 全部授权成功')
        return true
      } else {
        // 部分授权
        console.log('[订阅消息] 部分授权:', result.acceptedCount, '/', result.total)
        return result.acceptedCount > 0
      }
    } else {
      // 授权失败
      if (result.reason === 'no_template') {
        // 未配置模板ID，不影响业务操作
        console.warn('[订阅消息] 未配置模板ID')
        return true
      }
      
      if (result.message) {
        wx.showToast({
          title: result.message,
          icon: 'none',
          duration: 2000
        })
      }
      return false
    }
  } catch (err) {
    console.error('[订阅消息] 请求异常:', err)
    // 异常不影响业务操作
    return true
  }
}

/**
 * 配置模板ID
 * 用于动态配置模板ID（如从服务器获取）
 * 
 * @param {Object} templates 模板配置
 */
function setTemplateIds(templates) {
  if (templates.hazardNotify) {
    TEMPLATE_IDS.hazardNotify = templates.hazardNotify
  }
  if (templates.rectifyRemind) {
    TEMPLATE_IDS.rectifyRemind = templates.rectifyRemind
  }
  if (templates.resultNotify) {
    TEMPLATE_IDS.resultNotify = templates.resultNotify
  }
  console.log('[订阅消息] 模板ID已配置:', TEMPLATE_IDS)
}

// 导出
module.exports = {
  TEMPLATE_IDS,
  requestSubscribe,
  checkSubscribeSetting,
  requestBeforeAction,
  setTemplateIds,
  getActiveTemplateIds
}
