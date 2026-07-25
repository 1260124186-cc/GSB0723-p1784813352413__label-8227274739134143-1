/**
 * 隐患详情页面
 *
 * 功能说明：
 * 1. 展示隐患详细信息（基本信息、图片、AI分析、法规等）
 * 2. 显示处理流程和操作日志
 * 3. 根据用户权限显示操作按钮（推送、指派、整改、复查、验收）
 * 4. 处理各种操作的交互逻辑
 *
 * @author hazard-inspection
 * @version 1.0.0
 */

// 引入API服务
const { hazardApi, userApi } = require('../../services/api')
// 引入订阅消息服务
const { requestBeforeAction } = require('../../services/subscribe')
// 引入工具函数
const { showSuccess, showError, showConfirm, getStatusText, getStatusClass, getLevelText } = require('../../utils/util')

// 班组长层级阈值(复核/放宽时限权限)
const LEVEL_LEADER = 2

// 获取应用实例
const app = getApp()

Page({
  /**
   * 页面数据
   */
  data: {
    // ========== 隐患数据 ==========
    /** 隐患ID */
    hazardId: null,
    /** 隐患详情 */
    hazard: null,
    /** 是否正在加载 */
    loading: true,

    // ========== 用户信息 ==========
    /** 当前用户 */
    currentUser: null,

    // ========== 操作权限 ==========
    /** 是否可以推送 */
    canPush: false,
    /** 是否可以指派 */
    canAssign: false,
    /** 是否可以整改 */
    canRectify: false,
    /** 是否可以复查 */
    canReview: false,
    /** 是否可以验收 */
    canAccept: false,

    // ========== 弹窗相关 ==========
    /** 是否显示指派弹窗 */
    showAssignPopup: false,
    /** 可指派的用户列表 */
    assignableUsers: [],
    /** 选中的指派用户ID */
    selectedAssigneeId: null,

    /** 是否显示复查/验收弹窗 */
    showReviewPopup: false,
    /** 复查/验收类型 */
    reviewType: '',  // 'review' 或 'accept'
    /** 复查/验收备注 */
    reviewRemark: '',

    /** 是否显示复核弹窗(停工高风险) */
    showRecheckPopup: false,
    /** 复核备注 */
    recheckRemark: '',

    // ========== 状态常量（供模板使用） ==========
    STATUS: {
      PENDING: 0,
      PUSHED: 1,
      RECTIFYING: 2,
      REVIEWING: 3,
      ACCEPTING: 4,
      CLOSED: 5,
      REJECTED: 6,
      RECHECKING: 7
    }
  },

  /**
   * 生命周期函数--监听页面加载
   * @param {Object} options 页面参数
   */
  onLoad(options) {
    console.log('[详情页面] 页面加载, 参数:', options)

    if (!options.id) {
      showError('参数错误')
      setTimeout(() => wx.navigateBack(), 1500)
      return
    }

    this.setData({ hazardId: parseInt(options.id) })
    this.loadData()
  },

  /**
   * 生命周期函数--监听页面显示
   * 每次页面显示时刷新数据（从整改页面返回时会触发）
   */
  onShow() {
    // 如果已经有hazardId，说明不是首次加载，需要刷新数据
    if (this.data.hazardId) {
      console.log('[详情页面] 页面显示，刷新数据')
      this.loadData()
    }
  },

  /**
   * 页面相关事件处理函数--监听用户下拉动作
   */
  onPullDownRefresh() {
    this.loadData().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  // ==================== 数据加载 ====================

  /**
   * 加载页面数据
   */
  async loadData() {
    this.setData({ loading: true })

    try {
      // 并行加载隐患详情和用户信息
      const [hazard, userInfo] = await Promise.all([
        hazardApi.getDetail(this.data.hazardId),
        this.getCurrentUser()
      ])

      console.log('[详情页面] 隐患数据:', hazard)
      console.log('[详情页面] 用户信息:', userInfo)

      // 格式化隐患数据
      const formattedHazard = this.formatHazard(hazard)

      // 计算操作权限
      const permissions = this.calculatePermissions(formattedHazard, userInfo)

      this.setData({
        hazard: formattedHazard,
        currentUser: userInfo,
        loading: false,
        ...permissions
      })

    } catch (err) {
      console.error('[详情页面] 加载失败:', err)
      this.setData({ loading: false })

      // 使用增强的错误处理
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      // 提供重试选项
      const retried = await showErrorWithRetry(errMsg, () => this.loadData(), {
        title: '加载失败',
        retryText: '重新加载',
        cancelText: '返回'
      })

      if (!retried) {
        // 用户选择返回
        wx.navigateBack()
      }
    }
  },

  /**
   * 获取当前用户信息
   * @returns {Promise<Object>} 用户信息
   */
  async getCurrentUser() {
    // 优先使用缓存的用户信息
    if (app.globalData.userInfo) {
      return app.globalData.userInfo
    }

    const userInfo = await userApi.getInfo()
    app.globalData.userInfo = userInfo
    return userInfo
  },

  /**
   * 计算用户操作权限
   * @param {Object} hazard 隐患信息
   * @param {Object} user 用户信息
   * @returns {Object} 权限对象
   */
  calculatePermissions(hazard, user) {
    const { STATUS } = this.data
    const userId = user.id
    const userLevel = user.level
    const hazardStatus = hazard.status
    const hazardLevel = hazard.currentLevel

    // 复核权限: 待复核状态且用户为班组长(含)以上
    const canRecheck = hazardStatus === STATUS.RECHECKING && userLevel >= LEVEL_LEADER

    return {
      // 推送权限：待处理或已推送状态，且用户是上报人或当前层级用户，且未达最高层级
      canPush: (hazardStatus === STATUS.PENDING || hazardStatus === STATUS.PUSHED) &&
               (hazard.reporterId === userId || userLevel >= hazardLevel) &&
               hazardLevel < 5,

      // 指派权限：待处理或已推送状态，且用户层级>=当前处理层级
      canAssign: (hazardStatus === STATUS.PENDING || hazardStatus === STATUS.PUSHED) &&
                 userLevel >= hazardLevel,

      // 整改权限：整改中状态，且用户是被指派人
      canRectify: hazardStatus === STATUS.RECTIFYING &&
                  hazard.assigneeId === userId,

      // 复查权限：待复查状态，且用户层级>=当前处理层级
      canReview: hazardStatus === STATUS.REVIEWING &&
                 userLevel >= hazardLevel,

      // 验收权限：待验收状态，且用户层级>=4
      canAccept: hazardStatus === STATUS.ACCEPTING &&
                 userLevel >= 4,

      // 停工高风险复核权限
      canRecheck
    }
  },

  /**
   * 格式化隐患数据
   * @param {Object} hazard 原始隐患数据
   * @returns {Object} 格式化后的隐患数据
   */
  formatHazard(hazard) {
    // 解析AI分析结果
    let parsedAiAnalysis = null
    console.log('[详情页面] 原始aiAnalysis:', hazard.aiAnalysis, '类型:', typeof hazard.aiAnalysis)

    if (hazard.aiAnalysis) {
      try {
        let aiResult = hazard.aiAnalysis

        // 如果是字符串，尝试解析JSON
        if (typeof aiResult === 'string') {
          // 尝试提取JSON部分
          const jsonMatch = aiResult.match(/\{[\s\S]*\}/)
          if (jsonMatch) {
            aiResult = JSON.parse(jsonMatch[0])
          } else {
            aiResult = JSON.parse(aiResult)
          }
        }

        console.log('[详情页面] 解析后aiResult:', aiResult)

        const severityTextMap = {
          'high': '高危',
          'medium': '中危',
          'low': '低危',
          'safe': '安全'
        }

        // 确保hazards是数组
        const hazards = Array.isArray(aiResult.hazards) ? aiResult.hazards : []

        parsedAiAnalysis = {
          hasHazard: aiResult.hasHazard === true || hazards.length > 0,
          severity: aiResult.severity || (hazards.length > 0 ? 'medium' : 'safe'),
          severityText: severityTextMap[aiResult.severity] || (hazards.length > 0 ? '中危' : '安全'),
          hazardList: hazards.map((item, index) => ({
            index: index + 1,
            title: item.title || '安全隐患',
            description: item.description || '',
            suggestion: item.suggestion || ''
          })),
          regulations: aiResult.regulations || []
        }

        console.log('[详情页面] 最终parsedAiAnalysis:', parsedAiAnalysis)
      } catch (e) {
        console.error('[详情页面] 解析AI分析结果失败:', e, '原始数据:', hazard.aiAnalysis)
        // 解析失败时，显示原始内容
        parsedAiAnalysis = null
      }
    }

    return {
      ...hazard,
      statusText: getStatusText(hazard.status),
      statusClass: getStatusClass(hazard.status),
      createTimeText: this.formatDateTime(hazard.createTime),
      rectifyTimeText: hazard.rectifyTime ? this.formatDateTime(hazard.rectifyTime) : '',
      reviewTimeText: hazard.reviewTime ? this.formatDateTime(hazard.reviewTime) : '',
      acceptTimeText: hazard.acceptTime ? this.formatDateTime(hazard.acceptTime) : '',
      // 构建图片URL数组用于预览
      imageUrls: hazard.images ? hazard.images.map(img => img.imageUrl) : [],
      // 停工窗口整改前后图URL数组(供预览)
      beforeRectifyImagesUrls: hazard.beforeRectifyImages ? hazard.beforeRectifyImages.map(img => img.imageUrl) : [],
      afterRectifyImagesUrls: hazard.afterRectifyImages ? hazard.afterRectifyImages.map(img => img.imageUrl) : [],
      // 解析后的AI分析结果
      parsedAiAnalysis: parsedAiAnalysis
    }
  },

  /**
   * 格式化日期时间
   * @param {string} dateTime 日期时间字符串
   * @returns {string} 格式化后的字符串
   */
  formatDateTime(dateTime) {
    if (!dateTime) return ''
    // 处理 ISO 格式或其他格式
    const date = new Date(dateTime.replace(/-/g, '/').replace('T', ' '))
    if (isNaN(date.getTime())) return dateTime

    const year = date.getFullYear()
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    const hour = String(date.getHours()).padStart(2, '0')
    const minute = String(date.getMinutes()).padStart(2, '0')

    return `${year}-${month}-${day} ${hour}:${minute}`
  },

  // ==================== 推送操作 ====================

  /**
   * 推送隐患
   */
  async handlePush() {
    const { hazard } = this.data
    const nextLevel = hazard.currentLevel + 1

    // 确认推送
    const confirmed = await showConfirm(
      `确定将此隐患推送到${nextLevel}级（${getLevelText(nextLevel)}）处理吗？`
    )
    if (!confirmed) return

    // 请求订阅消息授权
    await requestBeforeAction('推送')

    try {
      wx.showLoading({ title: '推送中...', mask: true })
      await hazardApi.push(this.data.hazardId)
      wx.hideLoading()

      showSuccess('推送成功')
      this.loadData()  // 刷新数据

    } catch (err) {
      wx.hideLoading()
      console.error('[推送] 失败:', err)

      // 使用增强的错误处理
      const { parseErrorMessage } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      // 显示详细错误信息
      wx.showModal({
        title: '推送失败',
        content: errMsg,
        showCancel: false,
        confirmText: '我知道了'
      })
    }
  },

  // ==================== 指派操作 ====================

  /**
   * 显示指派弹窗
   */
  async showAssignPopup() {
    try {
      wx.showLoading({ title: '加载中...', mask: true })
      // 加载可指派的用户列表（层级<=当前处理层级的用户）
      const users = await userApi.getByLevel(this.data.hazard.currentLevel)
      wx.hideLoading()

      if (!users || users.length === 0) {
        showError('暂无可指派的用户')
        return
      }

      this.setData({
        showAssignPopup: true,
        assignableUsers: users,
        selectedAssigneeId: null
      })
    } catch (err) {
      wx.hideLoading()
      console.error('[指派] 加载用户列表失败:', err)

      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      await showErrorWithRetry(errMsg, () => this.showAssignPopup(), {
        title: '加载失败',
        retryText: '重试'
      })
    }
  },

  /**
   * 隐藏指派弹窗
   */
  hideAssignPopup() {
    this.setData({ showAssignPopup: false })
  },

  /**
   * 选择指派用户
   * @param {Object} e 事件对象
   */
  selectAssignee(e) {
    const { id } = e.currentTarget.dataset
    this.setData({ selectedAssigneeId: id })
  },

  /**
   * 确认指派
   */
  async confirmAssign() {
    const { selectedAssigneeId, assignableUsers } = this.data

    if (!selectedAssigneeId) {
      showError('请选择整改人')
      return
    }

    const assignee = assignableUsers.find(u => u.id === selectedAssigneeId)

    // 确认
    const confirmed = await showConfirm(`确定指派给 ${assignee.nickname} 进行整改吗？`)
    if (!confirmed) return

    // 请求订阅消息授权
    await requestBeforeAction('指派')

    try {
      wx.showLoading({ title: '指派中...', mask: true })
      await hazardApi.assign(this.data.hazardId, selectedAssigneeId)
      wx.hideLoading()

      this.hideAssignPopup()
      showSuccess('指派成功')
      this.loadData()

    } catch (err) {
      wx.hideLoading()
      console.error('[指派] 失败:', err)

      // 使用增强的错误处理
      const { parseErrorMessage } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      wx.showModal({
        title: '指派失败',
        content: errMsg,
        showCancel: false,
        confirmText: '我知道了'
      })
    }
  },

  // ==================== 整改操作 ====================

  /**
   * 跳转到整改页面
   */
  goToRectify() {
    wx.navigateTo({
      url: `/pages/rectify/rectify?id=${this.data.hazardId}`
    })
  },

  // ==================== 复查/验收操作 ====================

  /**
   * 显示复查弹窗
   */
  showReviewPopup() {
    this.setData({
      showReviewPopup: true,
      reviewType: 'review',
      reviewRemark: ''
    })
  },

  /**
   * 显示验收弹窗
   */
  showAcceptPopup() {
    this.setData({
      showReviewPopup: true,
      reviewType: 'accept',
      reviewRemark: ''
    })
  },

  /**
   * 隐藏复查/验收弹窗
   */
  hideReviewPopup() {
    this.setData({ showReviewPopup: false })
  },

  /**
   * 输入备注
   * @param {Object} e 事件对象
   */
  inputReviewRemark(e) {
    this.setData({ reviewRemark: e.detail.value })
  },

  /**
   * 复查/验收通过
   */
  async handlePass() {
    const { reviewType, reviewRemark } = this.data
    const isReview = reviewType === 'review'
    const actionText = isReview ? '复查' : '验收'

    const confirmed = await showConfirm(`确定${actionText}通过吗？`)
    if (!confirmed) return

    await requestBeforeAction(actionText)

    try {
      wx.showLoading({ title: '处理中...', mask: true })

      const data = { passed: true, remark: reviewRemark }
      if (isReview) {
        await hazardApi.review(this.data.hazardId, data)
      } else {
        await hazardApi.accept(this.data.hazardId, data)
      }

      wx.hideLoading()
      this.hideReviewPopup()
      showSuccess(`${actionText}通过`)
      this.loadData()

    } catch (err) {
      wx.hideLoading()
      console.error(`[${actionText}] 失败:`, err)

      // 使用增强的错误处理
      const { parseErrorMessage } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      wx.showModal({
        title: `${actionText}失败`,
        content: errMsg,
        showCancel: false,
        confirmText: '我知道了'
      })
    }
  },

  /**
   * 复查/验收不通过
   */
  async handleReject() {
    const { reviewType, reviewRemark } = this.data
    const isReview = reviewType === 'review'
    const actionText = isReview ? '复查' : '验收'

    if (!reviewRemark || reviewRemark.trim().length < 5) {
      showError('请填写不通过的原因（至少5个字）')
      return
    }

    const confirmed = await showConfirm(`确定${actionText}不通过吗？将退回上一步骤。`)
    if (!confirmed) return

    await requestBeforeAction(actionText)

    try {
      wx.showLoading({ title: '处理中...', mask: true })

      const data = { passed: false, remark: reviewRemark }
      if (isReview) {
        await hazardApi.review(this.data.hazardId, data)
      } else {
        await hazardApi.accept(this.data.hazardId, data)
      }

      wx.hideLoading()
      this.hideReviewPopup()
      showSuccess(`已退回`)
      this.loadData()

    } catch (err) {
      wx.hideLoading()
      console.error(`[${actionText}] 失败:`, err)

      // 使用增强的错误处理
      const { parseErrorMessage } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      wx.showModal({
        title: `${actionText}失败`,
        content: errMsg,
        showCancel: false,
        confirmText: '我知道了'
      })
    }
  },

  // ==================== 停工窗口复核 ====================

  showRecheckPopup() {
    this.setData({ showRecheckPopup: true, recheckRemark: '' })
  },

  hideRecheckPopup() {
    this.setData({ showRecheckPopup: false })
  },

  inputRecheckRemark(e) {
    this.setData({ recheckRemark: e.detail.value })
  },

  async handleRecheckPass() {
    const confirmed = await showConfirm('确定复核通过吗? 通过后将进入待验收环节。')
    if (!confirmed) return
    await requestBeforeAction('复核')
    try {
      wx.showLoading({ title: '处理中...', mask: true })
      await hazardApi.recheck(this.data.hazardId, { passed: true, remark: this.data.recheckRemark })
      wx.hideLoading()
      this.hideRecheckPopup()
      showSuccess('复核通过')
      this.loadData()
    } catch (err) {
      wx.hideLoading()
      console.error('[复核] 失败:', err)
      const { parseErrorMessage } = require('../../utils/util')
      wx.showModal({ title: '复核失败', content: parseErrorMessage(err), showCancel: false, confirmText: '我知道了' })
    }
  },

  async handleRecheckFail() {
    const { recheckRemark } = this.data
    if (!recheckRemark || recheckRemark.trim().length < 5) {
      showError('请填写复核不通过原因(至少5个字)')
      return
    }
    const confirmed = await showConfirm('确定复核不通过吗? 将退回整改。48小时内两次不通过将自动标记为重点跟踪。')
    if (!confirmed) return
    await requestBeforeAction('复核')
    try {
      wx.showLoading({ title: '处理中...', mask: true })
      await hazardApi.recheck(this.data.hazardId, { passed: false, remark: recheckRemark })
      wx.hideLoading()
      this.hideRecheckPopup()
      showSuccess('已退回整改')
      this.loadData()
    } catch (err) {
      wx.hideLoading()
      console.error('[复核] 失败:', err)
      const { parseErrorMessage } = require('../../utils/util')
      wx.showModal({ title: '复核失败', content: parseErrorMessage(err), showCancel: false, confirmText: '我知道了' })
    }
  },

  // ==================== 工具方法 ====================

  /**
   * 预览图片
   * @param {Object} e 事件对象
   */
  previewImage(e) {
    const { url, urls } = e.currentTarget.dataset
    wx.previewImage({
      current: url,
      urls: urls || [url]
    })
  },

  previewFollowupImage(e) {
    const { url, urls } = e.currentTarget.dataset
    wx.previewImage({
      current: url,
      urls: urls || [url]
    })
  },

  /**
   * 获取状态文本（供模板使用）
   * @param {number} status 状态码
   * @returns {string} 状态文本
   */
  getStatusText(status) {
    return getStatusText(status)
  },

  /**
   * 获取状态样式类（供模板使用）
   * @param {number} status 状态码
   * @returns {string} 样式类名
   */
  getStatusClass(status) {
    return getStatusClass(status)
  },

  /**
   * 获取层级文本（供模板使用）
   * @param {number} level 层级
   * @returns {string} 层级文本
   */
  getLevelText(level) {
    return getLevelText(level)
  }
})
