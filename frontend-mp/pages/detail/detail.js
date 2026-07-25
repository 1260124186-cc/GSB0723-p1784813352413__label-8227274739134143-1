const { hazardApi, userApi } = require('../../services/api')
const { requestBeforeAction } = require('../../services/subscribe')
const { showSuccess, showError, showConfirm, getStatusText, getStatusClass, getLevelText } = require('../../utils/util')

const app = getApp()

Page({
  data: {
    hazardId: null,
    hazard: null,
    loading: true,

    currentUser: null,

    canPush: false,
    canAssign: false,
    canRectify: false,
    canReview: false,
    canRecheck: false,
    canAccept: false,

    showAssignPopup: false,
    assignableUsers: [],
    selectedAssigneeId: null,

    showReviewPopup: false,
    reviewType: '',
    reviewRemark: '',

    STATUS: {
      PENDING: 0,
      PUSHED: 1,
      RECTIFYING: 2,
      REVIEWING: 3,
      ACCEPTING: 4,
      CLOSED: 5,
      RECHECKING: 7
    }
  },

  onLoad(options) {
    if (!options.id) {
      showError('参数错误')
      setTimeout(() => wx.navigateBack(), 1500)
      return
    }
    this.setData({ hazardId: parseInt(options.id) })
    this.loadData()
  },

  onShow() {
    if (this.data.hazardId) {
      this.loadData()
    }
  },

  onPullDownRefresh() {
    this.loadData().finally(() => wx.stopPullDownRefresh())
  },

  async loadData() {
    this.setData({ loading: true })
    try {
      const [hazard, userInfo] = await Promise.all([
        hazardApi.getDetail(this.data.hazardId),
        this.getCurrentUser()
      ])

      const formattedHazard = this.formatHazard(hazard)
      const permissions = this.calculatePermissions(formattedHazard, userInfo)

      let beforeImageUrls = []
      let afterImageUrls = []
      let rectifyImageUrls = []
      if (formattedHazard.beforeImages) {
        beforeImageUrls = formattedHazard.beforeImages.map(img => img.imageUrl)
      }
      if (formattedHazard.afterImages) {
        afterImageUrls = formattedHazard.afterImages.map(img => img.imageUrl)
      }
      if (formattedHazard.rectifyImages) {
        rectifyImageUrls = formattedHazard.rectifyImages.map(img => img.imageUrl)
      }

      this.setData({
        hazard: formattedHazard,
        currentUser: userInfo,
        loading: false,
        beforeImageUrls,
        afterImageUrls,
        rectifyImageUrls,
        ...permissions
      })
    } catch (err) {
      console.error('[详情页面] 加载失败:', err)
      this.setData({ loading: false })
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      const retried = await showErrorWithRetry(parseErrorMessage(err), () => this.loadData(), {
        title: '加载失败', retryText: '重新加载', cancelText: '返回'
      })
      if (!retried) wx.navigateBack()
    }
  },

  async getCurrentUser() {
    if (app.globalData.userInfo) return app.globalData.userInfo
    const userInfo = await userApi.getInfo()
    app.globalData.userInfo = userInfo
    return userInfo
  },

  calculatePermissions(hazard, user) {
    const { STATUS } = this.data
    const userId = user.id
    const userLevel = user.level
    const hazardStatus = hazard.status
    const hazardLevel = hazard.currentLevel

    const isRechecking = hazardStatus === STATUS.RECHECKING

    return {
      canPush: (hazardStatus === STATUS.PENDING || hazardStatus === STATUS.PUSHED) &&
               (hazard.reporterId === userId || userLevel >= hazardLevel) &&
               hazardLevel < 5,

      canAssign: (hazardStatus === STATUS.PENDING || hazardStatus === STATUS.PUSHED) &&
                 userLevel >= hazardLevel,

      canRectify: hazardStatus === STATUS.RECTIFYING &&
                  hazard.assigneeId === userId,

      canReview: hazardStatus === STATUS.REVIEWING &&
                 userLevel >= hazardLevel,

      canRecheck: isRechecking &&
                  userLevel >= 2,

      canAccept: hazardStatus === STATUS.ACCEPTING &&
                 userLevel >= 4
    }
  },

  formatHazard(hazard) {
    let parsedAiAnalysis = null
    if (hazard.aiAnalysis) {
      try {
        let aiResult = hazard.aiAnalysis
        if (typeof aiResult === 'string') {
          const jsonMatch = aiResult.match(/\{[\s\S]*\}/)
          if (jsonMatch) aiResult = JSON.parse(jsonMatch[0])
          else aiResult = JSON.parse(aiResult)
        }

        const severityTextMap = { 'high': '高危', 'medium': '中危', 'low': '低危', 'safe': '安全' }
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
      } catch (e) { parsedAiAnalysis = null }
    }

    return {
      ...hazard,
      statusText: getStatusText(hazard.status),
      statusClass: getStatusClass(hazard.status),
      createTimeText: this.formatDateTime(hazard.createTime),
      rectifyTimeText: hazard.rectifyTime ? this.formatDateTime(hazard.rectifyTime) : '',
      reviewTimeText: hazard.reviewTime ? this.formatDateTime(hazard.reviewTime) : '',
      acceptTimeText: hazard.acceptTime ? this.formatDateTime(hazard.acceptTime) : '',
      recheckTimeText: hazard.recheckTime ? this.formatDateTime(hazard.recheckTime) : '',
      imageUrls: hazard.images ? hazard.images.map(img => img.imageUrl) : [],
      parsedAiAnalysis
    }
  },

  formatDateTime(dateTime) {
    if (!dateTime) return ''
    const date = new Date(dateTime.replace(/-/g, '/').replace('T', ' '))
    if (isNaN(date.getTime())) return dateTime
    const pad = n => String(n).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth()+1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
  },

  async handlePush() {
    const { hazard } = this.data
    const nextLevel = hazard.currentLevel + 1
    const confirmed = await showConfirm(`确定将此隐患推送到${nextLevel}级（${getLevelText(nextLevel)}）处理吗？`)
    if (!confirmed) return
    await requestBeforeAction('推送')
    try {
      wx.showLoading({ title: '推送中...', mask: true })
      await hazardApi.push(this.data.hazardId)
      wx.hideLoading()
      showSuccess('推送成功')
      this.loadData()
    } catch (err) {
      wx.hideLoading()
      const { parseErrorMessage } = require('../../utils/util')
      wx.showModal({ title: '推送失败', content: parseErrorMessage(err), showCancel: false })
    }
  },

  async showAssignPopup() {
    try {
      wx.showLoading({ title: '加载中...', mask: true })
      const users = await userApi.getByLevel(this.data.hazard.currentLevel)
      wx.hideLoading()
      if (!users || users.length === 0) { showError('暂无可指派的用户'); return }
      this.setData({ showAssignPopup: true, assignableUsers: users, selectedAssigneeId: null })
    } catch (err) {
      wx.hideLoading()
      showError('加载用户列表失败')
    }
  },

  hideAssignPopup() { this.setData({ showAssignPopup: false }) },

  selectAssignee(e) {
    this.setData({ selectedAssigneeId: e.currentTarget.dataset.id })
  },

  async confirmAssign() {
    const { selectedAssigneeId, assignableUsers } = this.data
    if (!selectedAssigneeId) { showError('请选择整改人'); return }
    const assignee = assignableUsers.find(u => u.id === selectedAssigneeId)
    const confirmed = await showConfirm(`确定指派给 ${assignee.nickname} 进行整改吗？`)
    if (!confirmed) return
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
      wx.showModal({ title: '指派失败', content: err.message || '未知错误', showCancel: false })
    }
  },

  goToRectify() {
    wx.navigateTo({ url: `/pages/rectify/rectify?id=${this.data.hazardId}` })
  },

  showReviewPopup() {
    this.setData({ showReviewPopup: true, reviewType: 'review', reviewRemark: '' })
  },

  showRecheckPopup() {
    this.setData({ showReviewPopup: true, reviewType: 'recheck', reviewRemark: '' })
  },

  showAcceptPopup() {
    this.setData({ showReviewPopup: true, reviewType: 'accept', reviewRemark: '' })
  },

  hideReviewPopup() { this.setData({ showReviewPopup: false }) },

  inputReviewRemark(e) { this.setData({ reviewRemark: e.detail.value }) },

  async handlePass() {
    const { reviewType, reviewRemark } = this.data
    const isReview = reviewType === 'review'
    const isRecheck = reviewType === 'recheck'
    const actionText = isReview ? '复查' : isRecheck ? '复核' : '验收'

    const confirmed = await showConfirm(`确定${actionText}通过吗？`)
    if (!confirmed) return
    await requestBeforeAction(actionText)

    try {
      wx.showLoading({ title: '处理中...', mask: true })
      const data = { passed: true, remark: reviewRemark }
      if (isReview) await hazardApi.review(this.data.hazardId, data)
      else if (isRecheck) await hazardApi.recheck(this.data.hazardId, data)
      else await hazardApi.accept(this.data.hazardId, data)

      wx.hideLoading()
      this.hideReviewPopup()
      showSuccess(`${actionText}通过`)
      this.loadData()
    } catch (err) {
      wx.hideLoading()
      const { parseErrorMessage } = require('../../utils/util')
      wx.showModal({ title: `${actionText}失败`, content: parseErrorMessage(err), showCancel: false })
    }
  },

  async handleReject() {
    const { reviewType, reviewRemark } = this.data
    const isReview = reviewType === 'review'
    const isRecheck = reviewType === 'recheck'
    const actionText = isReview ? '复查' : isRecheck ? '复核' : '验收'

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
      if (isReview) await hazardApi.review(this.data.hazardId, data)
      else if (isRecheck) await hazardApi.recheck(this.data.hazardId, data)
      else await hazardApi.accept(this.data.hazardId, data)

      wx.hideLoading()
      this.hideReviewPopup()
      showSuccess('已退回')
      this.loadData()
    } catch (err) {
      wx.hideLoading()
      const { parseErrorMessage } = require('../../utils/util')
      wx.showModal({ title: `${actionText}失败`, content: parseErrorMessage(err), showCancel: false })
    }
  },

  previewImage(e) {
    const { url, urls } = e.currentTarget.dataset
    wx.previewImage({ current: url, urls: urls || [url] })
  },

  previewFollowUpImage(e) {
    const { url, urls } = e.currentTarget.dataset
    wx.previewImage({ current: url, urls: urls || [url] })
  }
})
