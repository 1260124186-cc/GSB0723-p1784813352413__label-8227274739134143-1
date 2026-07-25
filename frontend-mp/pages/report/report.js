/**
 * 隐患上报页面
 *
 * 功能说明：
 * 1. 选择/拍摄现场图片（最多9张）
 * 2. AI智能分析图片中的安全隐患
 * 3. 展示AI分析结果和匹配的法规
 * 4. 用户可选择/确认违反的法规
 * 5. 填写隐患描述
 * 6. 提交隐患
 *
 * @author hazard-inspection
 * @version 1.0.0
 */

// 引入API服务
const { hazardApi, aiApi, regulationApi, fileApi } = require('../../services/api')
// 引入订阅消息服务
const { requestBeforeAction } = require('../../services/subscribe')
// 引入工具函数
const { showSuccess, showError, showConfirm, checkLogin } = require('../../utils/util')

Page({
  /**
   * 页面数据
   */
  data: {
    // ========== 图片相关 ==========
    /** 已选择的图片列表 */
    images: [],
    /** 最大图片数量 */
    maxImages: 9,

    // ========== AI分析相关 ==========
    /** 是否正在分析 */
    analyzing: false,
    /** AI分析结果（原始） */
    analysisResult: null,
    /** 解析后的分析数据 */
    parsedAnalysis: null,
    /** AI分析进度 */
    analysisProgress: 0,
    /** 当前分析的图片索引 */
    currentAnalyzingIndex: 0,
    /** 总共需要分析的图片数 */
    totalAnalyzingCount: 0,

    // ========== 法规相关 ==========
    /** 法规列表 */
    regulations: [],
    /** 已选择的法规ID列表 */
    selectedRegulationIds: [],
    /** 是否显示法规选择弹窗 */
    showRegulationPicker: false,

    // ========== 表单数据 ==========
    /** 隐患描述 */
    description: '',
    /** 描述字数限制 */
    maxDescLength: 500,

    // ========== 停工窗口相关 ==========
    /** 有效停工窗口列表 */
    shutdownWindows: [],
    /** 窗口选择器索引(-1=不选，日常隐患) */
    windowIndex: -1,
    /** 已选窗口ID */
    shutdownWindowId: null,
    /** 区域等级选项(公用工程已按装置+班次口径拆出，不再作为区域等级) */
    areaLevelOptions: [
      { label: '甲类', value: 1 },
      { label: '乙类', value: 2 },
      { label: '丙类', value: 3 }
    ],
    /** 区域等级选择索引 */
    areaLevelIndex: -1,
    /** 检查点位 */
    checkPoint: '',
    /** 停工隐患分类选项 */
    categoryOptions: [
      { label: '动火作业隔离不到位', value: 1 },
      { label: '临时用电不规范', value: 2 },
      { label: '盲板抽堵标识不一致', value: 3 },
      { label: '受限空间监护缺失', value: 4 }
    ],
    /** 分类选择索引 */
    categoryIndex: -1,
    /** 人工整改时限(可选，格式 YYYY-MM-DD HH:mm) */
    manualDeadline: '',
    /** 当前用户层级(用于人工时限权限提示) */
    userLevel: 1,

    // ========== 提交相关 ==========
    /** 是否正在提交 */
    submitting: false
  },

  /**
   * 生命周期函数--监听页面加载
   */
  async onLoad() {
    console.log('[上报页面] 页面加载')

    // 检查登录状态
    const isLoggedIn = await checkLogin({ tip: '请先登录后再上报隐患' })
    if (!isLoggedIn) {
      // 未登录，返回上一页
      wx.navigateBack()
      return
    }

    // 预加载法规列表
    this.loadRegulations()
    // 预加载有效停工窗口
    this.loadShutdownWindows()
    // 读取当前用户层级(用于人工时限权限提示)
    const app = getApp()
    const userInfo = (app && app.globalData && app.globalData.userInfo) || {}
    this.setData({ userLevel: userInfo.level || 1 })
  },

  /**
   * 生命周期函数--监听页面显示
   */
  onShow() {
    // 页面显示时不再自动登录，由onLoad处理
  },

  /**
   * 生命周期函数--监听页面卸载
   */
  onUnload() {
    // 页面卸载时重置上传队列，避免残留任务
    const { resetUploadQueue } = require('../../utils/request')
    resetUploadQueue()
  },

  // ==================== 图片处理 ====================

  /**
   * 选择图片
   * 支持从相册选择或拍照
   */
  chooseImage() {
    const { images, maxImages } = this.data
    const remaining = maxImages - images.length

    if (remaining <= 0) {
      showError(`最多只能选择${maxImages}张图片`)
      return
    }

    wx.chooseMedia({
      count: remaining,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      camera: 'back',
      success: (res) => {
        console.log('[选择图片] 成功:', res.tempFiles.length, '张')

        // 添加到图片列表
        const newImages = res.tempFiles.map(file => ({
          path: file.tempFilePath,
          size: file.size,
          uploaded: false,  // 是否已上传
          url: ''           // 上传后的URL
        }))

        this.setData({
          images: [...images, ...newImages]
        })
      },
      fail: (err) => {
        if (!err.errMsg.includes('cancel')) {
          console.error('[选择图片] 失败:', err)
          showError('选择图片失败')
        }
      }
    })
  },

  /**
   * 预览图片
   * @param {Object} e 事件对象
   */
  previewImage(e) {
    const { index } = e.currentTarget.dataset
    const { images } = this.data

    wx.previewImage({
      current: images[index].path,
      urls: images.map(img => img.path)
    })
  },

  /**
   * 删除图片
   * @param {Object} e 事件对象
   */
  deleteImage(e) {
    const { index } = e.currentTarget.dataset
    const { images } = this.data

    // 删除对应图片
    images.splice(index, 1)
    this.setData({ images })

    // 如果有AI分析结果，提示用户可能需要重新分析
    if (this.data.parsedAnalysis && images.length > 0) {
      showConfirm('图片已删除，是否重新分析？').then(confirm => {
        if (confirm) {
          this.startAiAnalysis()
        }
      })
    } else if (images.length === 0) {
      // 清空分析结果
      this.setData({
        analysisResult: null,
        parsedAnalysis: null
      })
    }
  },

  // ==================== AI分析 ====================

  /**
   * 开始AI分析（分析所有图片）
   */
  async startAiAnalysis() {
    const { images, analyzing } = this.data

    // 防止重复点击
    if (analyzing) {
      console.log('[AI分析] 正在分析中，忽略重复点击')
      return
    }

    if (images.length === 0) {
      showError('请先选择图片')
      return
    }

    console.log('[AI分析] 开始分析', images.length, '张图片')

    this.setData({
      analyzing: true,
      analysisProgress: 0,
      analysisResult: null,
      parsedAnalysis: null,
      currentAnalyzingIndex: 0,
      totalAnalyzingCount: images.length
    })

    try {
      // 收集所有图片的分析结果
      const allHazards = []
      const allRegulations = []
      let hasAnyHazard = false
      let highestSeverity = 'safe'

      for (let i = 0; i < images.length; i++) {
        this.setData({
          currentAnalyzingIndex: i + 1,
          analysisProgress: Math.floor((i / images.length) * 100)
        })

        console.log(`[AI分析] 分析第 ${i + 1}/${images.length} 张图片`)

        // 添加延迟，避免微信开发工具的并发限制（第一张不需要等待）
        if (i > 0) {
          await new Promise(resolve => setTimeout(resolve, 3000))
        }

        // 调用AI分析接口
        const result = await aiApi.analyzeImage(images[i].path)
        console.log(`[AI分析] 第 ${i + 1} 张原始返回:`, result)

        // 解析单张图片的结果
        const parsed = aiApi.parseAnalysisResult(result)
        console.log(`[AI分析] 第 ${i + 1} 张解析结果:`, JSON.stringify(parsed))

        // 只有存在隐患的图片才合并结果
        if (parsed.hasHazard) {
          hasAnyHazard = true
          console.log(`[AI分析] 第 ${i + 1} 张有隐患，hazardList:`, parsed.hazardList)

          // 合并隐患列表
          if (parsed.hazardList && parsed.hazardList.length > 0) {
            for (const item of parsed.hazardList) {
              // 避免重复（根据描述判断）
              const isDuplicate = allHazards.some(h =>
                h.description && item.description && h.description === item.description
              )
              if (!isDuplicate && item.description) {
                allHazards.push({
                  title: item.title || '安全隐患',
                  description: item.description,
                  suggestion: item.suggestion || ''
                })
                console.log(`[AI分析] 添加隐患:`, item.title, item.description)
              }
            }
          }

          // 合并法规（用于自动勾选）
          if (parsed.regulations && parsed.regulations.length > 0) {
            for (const reg of parsed.regulations) {
              const regName = typeof reg === 'string' ? reg : (reg.name || reg.title || '')
              if (regName && !allRegulations.includes(regName)) {
                allRegulations.push(regName)
              }
            }
          }

          // 取最高严重程度
          if (parsed.severity === 'high') {
            highestSeverity = 'high'
          } else if (parsed.severity === 'medium' && highestSeverity !== 'high') {
            highestSeverity = 'medium'
          } else if (parsed.severity === 'low' && highestSeverity === 'safe') {
            highestSeverity = 'low'
          }
        }
      }

      console.log('[AI分析] 合并后的所有隐患:', allHazards)
      console.log('[AI分析] 合并后的所有法规:', allRegulations)

      // 重新编号
      const numberedHazards = allHazards.map((item, index) => ({
        ...item,
        index: index + 1
      }))

      // 构建最终的解析结果
      const finalParsed = {
        hasHazard: hasAnyHazard,
        severity: hasAnyHazard ? highestSeverity : 'safe',
        severityText: hasAnyHazard ? aiApi.getSeverityText(highestSeverity) : '安全',
        hazardList: numberedHazards,
        regulations: allRegulations
      }

      console.log('[AI分析] 最终结果:', JSON.stringify(finalParsed))

      this.setData({
        analyzing: false,
        analysisProgress: 100,
        analysisResult: JSON.stringify(finalParsed),
        parsedAnalysis: finalParsed
      })

      // 自动勾选AI返回的法规
      if (allRegulations.length > 0) {
        await this.autoSelectRegulations(allRegulations)
      }

      if (hasAnyHazard) {
        showSuccess('分析完成')
      } else {
        showSuccess('未检测到隐患')
      }

    } catch (err) {
      console.error('[AI分析] 分析失败:', err)
      this.setData({
        analyzing: false,
        analysisProgress: 0,
        currentAnalyzingIndex: 0,
        totalAnalyzingCount: 0
      })

      // 使用增强的错误处理
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      // 提供重试选项
      const retried = await showErrorWithRetry(errMsg, () => this.startAiAnalysis(), {
        title: 'AI分析失败',
        retryText: '重新分析'
      })

      if (!retried) {
        console.log('[AI分析] 用户取消重试')
      }
    }
  },

  /**
   * 自动勾选AI返回的法规
   * @param {Array} aiRegulations AI返回的法规列表
   */
  async autoSelectRegulations(aiRegulations) {
    try {
      const { regulations } = this.data
      const selectedIds = []

      console.log('[法规匹配] AI返回法规:', aiRegulations)
      console.log('[法规匹配] 本地法规列表:', regulations.length, '条')

      // 遍历AI返回的法规，在本地法规列表中查找匹配
      for (const aiReg of aiRegulations) {
        // 获取AI返回的法规名称
        const aiRegName = typeof aiReg === 'string' ? aiReg : (aiReg.title || aiReg.name || aiReg.code || '')

        if (!aiRegName) continue

        // 在本地法规列表中查找匹配
        const matched = regulations.find(reg => {
          // 完全匹配
          if (reg.code === aiRegName || reg.title === aiRegName) return true
          // 包含匹配
          if (reg.title && reg.title.includes(aiRegName)) return true
          if (aiRegName && reg.title && aiRegName.includes(reg.title)) return true
          // 部分匹配（取前10个字符）
          if (aiRegName.length > 10 && reg.title && reg.title.includes(aiRegName.substring(0, 10))) return true
          return false
        })

        if (matched && !selectedIds.includes(matched.id)) {
          selectedIds.push(matched.id)
          console.log('[法规匹配] 匹配成功:', aiRegName, '->', matched.title)
        }
      }

      if (selectedIds.length > 0) {
        // 更新regulations中的selected状态
        const updatedRegulations = regulations.map(reg => ({
          ...reg,
          selected: selectedIds.includes(reg.id)
        }))

        this.setData({
          selectedRegulationIds: selectedIds,
          regulations: updatedRegulations
        })
        console.log('[法规匹配] 自动选中法规:', selectedIds.length, '条')
      }
    } catch (err) {
      console.error('[法规匹配] 失败:', err)
    }
  },

  /**
   * 重新分析
   */
  reAnalyze() {
    const { images } = this.data
    if (images.length === 0) {
      showError('请先选择图片')
      return
    }
    this.startAiAnalysis()
  },

  // ==================== 法规选择 ====================

  /**
   * 加载法规列表
   */
  async loadRegulations() {
    try {
      console.log('[法规列表] 开始加载...')
      const regulations = await regulationApi.getList()
      console.log('[法规列表] 原始数据:', regulations)

      // 确保ID是数字类型，并添加selected属性
      const formattedRegulations = (regulations || []).map(reg => ({
        ...reg,
        id: Number(reg.id),
        selected: false
      }))

      this.setData({ regulations: formattedRegulations })
      console.log('[法规列表] 加载完成:', formattedRegulations.length, '条')
    } catch (err) {
      console.error('[法规列表] 加载失败:', err)
      wx.showToast({
        title: '法规加载失败',
        icon: 'none'
      })
    }
  },

  /**
   * 显示法规选择弹窗
   */
  showRegulationPicker() {
    this.setData({ showRegulationPicker: true })
  },

  /**
   * 隐藏法规选择弹窗
   */
  hideRegulationPicker() {
    this.setData({ showRegulationPicker: false })
  },

  /**
   * 切换法规选中状态
   * @param {Object} e 事件对象
   */
  toggleRegulation(e) {
    const id = Number(e.currentTarget.dataset.id)
    console.log('[法规选择] 点击法规ID:', id)

    let { selectedRegulationIds, regulations } = this.data
    // 确保数组中的ID都是数字类型
    selectedRegulationIds = selectedRegulationIds.map(Number)

    const index = selectedRegulationIds.indexOf(id)
    if (index === -1) {
      // 添加选中
      selectedRegulationIds.push(id)
      console.log('[法规选择] 选中:', id)
    } else {
      // 取消选中
      selectedRegulationIds.splice(index, 1)
      console.log('[法规选择] 取消:', id)
    }

    // 更新regulations中的selected状态
    const updatedRegulations = regulations.map(reg => ({
      ...reg,
      selected: selectedRegulationIds.includes(reg.id)
    }))

    this.setData({
      selectedRegulationIds: [...selectedRegulationIds],
      regulations: updatedRegulations
    })
    console.log('[法规选择] 当前选中:', this.data.selectedRegulationIds)
  },

  /**
   * 确认法规选择
   */
  confirmRegulations() {
    this.hideRegulationPicker()
    const count = this.data.selectedRegulationIds.length
    if (count > 0) {
      showSuccess(`已选择${count}条法规`)
    }
  },

  /**
   * 获取已选法规列表
   * @returns {Array} 已选法规列表
   */
  getSelectedRegulations() {
    const { regulations, selectedRegulationIds } = this.data
    return regulations.filter(reg => selectedRegulationIds.includes(reg.id))
  },

  // ==================== 表单输入 ====================

  /**
   * 输入隐患描述
   * @param {Object} e 事件对象
   */
  inputDescription(e) {
    this.setData({
      description: e.detail.value
    })
  },

  // ==================== 停工窗口 ====================

  /**
   * 加载有效停工窗口列表
   */
  async loadShutdownWindows() {
    try {
      const list = await hazardApi.getShutdownWindows()
      this.setData({ shutdownWindows: list || [] })
    } catch (err) {
      console.error('[上报页面] 加载停工窗口失败:', err)
    }
  },

  /**
   * 选择停工窗口
   */
  onWindowChange(e) {
    const idx = Number(e.detail.value)
    const win = this.data.shutdownWindows[idx]
    this.setData({
      windowIndex: idx,
      shutdownWindowId: win ? win.id : null
    })
  },

  /**
   * 清除停工窗口选择(切回日常隐患)
   */
  clearWindow() {
    this.setData({
      windowIndex: -1,
      shutdownWindowId: null,
      areaLevelIndex: -1,
      checkPoint: '',
      categoryIndex: -1,
      manualDeadline: ''
    })
  },

  /**
   * 选择区域等级
   */
  onAreaLevelChange(e) {
    this.setData({ areaLevelIndex: Number(e.detail.value) })
  },

  /**
   * 选择停工隐患分类
   */
  onCategoryChange(e) {
    this.setData({ categoryIndex: Number(e.detail.value) })
  },

  /**
   * 输入检查点位
   */
  inputCheckPoint(e) {
    this.setData({ checkPoint: e.detail.value })
  },

  /**
   * 选择人工整改时限(日期)
   */
  onDeadlineDateChange(e) {
    const time = this.data.manualDeadline.split(' ')[1] || '00:00'
    this.setData({ manualDeadline: `${e.detail.value} ${time}` })
  },

  /**
   * 选择人工整改时限(时间)
   */
  onDeadlineTimeChange(e) {
    const date = this.data.manualDeadline.split(' ')[0] ||
      (new Date().toISOString().slice(0, 10))
    this.setData({ manualDeadline: `${date} ${e.detail.value}` })
  },

  /**
   * 清除人工整改时限
   */
  clearManualDeadline() {
    this.setData({ manualDeadline: '' })
  },

  /**
   * 提交隐患
   * 先做表单验证；若验证中弹出“未选法规是否继续”的确认框，
   * validateForm 返回 false 并在用户点“继续提交”后异步回调 doSubmit()。
   */
  async submit() {
    // 1. 表单验证（未通过 或 需异步确认 时直接返回，由 doSubmit 承接后续提交）
    if (!this.validateForm()) {
      return
    }

    // 2. 验证通过，执行提交
    await this.doSubmit()
  },

  /**
   * 执行实际提交流程（授权 → 确认 → 上传 → 提交 → 跳转）
   */
  async doSubmit() {
    // 1. 请求订阅消息授权（用于后续接收处理通知）
    await requestBeforeAction('提交隐患')

    // 2. 确认提交
    const confirmed = await showConfirm('确定提交此隐患吗？')
    if (!confirmed) {
      return
    }

    this.setData({ submitting: true })

    try {
      // 3. 上传图片
      wx.showLoading({ title: '上传图片中...', mask: true })
      const imageUrls = await this.uploadImages()

      // 4. 构建提交数据
      const submitData = {
        description: this.data.description,
        aiAnalysis: this.data.analysisResult || '',
        imageUrls: imageUrls,
        regulationIds: this.data.selectedRegulationIds
      }

      // 4.1 停工窗口字段(选了窗口才带)
      if (this.data.shutdownWindowId) {
        submitData.shutdownWindowId = this.data.shutdownWindowId
        const areaOpt = this.data.areaLevelOptions[this.data.areaLevelIndex]
        const catOpt = this.data.categoryOptions[this.data.categoryIndex]
        submitData.areaLevel = areaOpt ? areaOpt.value : null
        submitData.shutdownCategory = catOpt ? catOpt.value : null
        submitData.checkPoint = this.data.checkPoint
        // 人工整改时限(可选)：转成后端可解析的 ISO 格式
        if (this.data.manualDeadline) {
          submitData.deadlineTime = this.data.manualDeadline.replace(' ', 'T') + ':00'
        }
      }

      console.log('[提交隐患] 数据:', submitData)

      // 5. 调用提交接口
      wx.showLoading({ title: '提交中...', mask: true })
      const hazardId = await hazardApi.submit(submitData)

      wx.hideLoading()

      console.log('[提交隐患] 成功, ID:', hazardId)

      // 6. 提交成功
      showSuccess('提交成功')

      // 7. 延迟跳转到详情页
      setTimeout(() => {
        wx.redirectTo({
          url: `/pages/detail/detail?id=${hazardId}`
        })
      }, 1500)

    } catch (err) {
      wx.hideLoading()
      console.error('[提交隐患] 失败:', err)

      // 使用增强的错误处理
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      const errMsg = parseErrorMessage(err)

      // 判断是否是可重试的错误
      const isRetryable = errMsg.includes('网络') || errMsg.includes('超时') || errMsg.includes('繁忙')

      if (isRetryable) {
        await showErrorWithRetry(errMsg, () => this.doSubmit(), {
          title: '提交失败',
          retryText: '重新提交'
        })
      } else {
        // 不可重试的错误，显示详细信息
        wx.showModal({
          title: '提交失败',
          content: errMsg,
          showCancel: false,
          confirmText: '我知道了'
        })
      }
    } finally {
      this.setData({ submitting: false })
    }
  },

  /**
   * 表单验证
   * @returns {boolean} 是否通过验证
   */
  validateForm() {
    const { images, description, selectedRegulationIds, parsedAnalysis } = this.data

    // 验证图片
    if (images.length === 0) {
      showError('请至少选择一张图片')
      return false
    }

    // 验证描述
    if (!description || description.trim().length < 10) {
      showError('请输入至少10个字的隐患描述')
      return false
    }

    // 停工窗口隐患：强制补全 区域等级 / 检查点位 / 隐患分类
    if (this.data.shutdownWindowId) {
      if (this.data.areaLevelIndex < 0) {
        showError('停工窗口隐患必须选择区域等级')
        return false
      }
      if (!this.data.checkPoint || !this.data.checkPoint.trim()) {
        showError('停工窗口隐患必须填写检查点位')
        return false
      }
      if (this.data.categoryIndex < 0) {
        showError('停工窗口隐患必须选择隐患分类')
        return false
      }
    }

    // 如果AI分析发现隐患但未选择法规，给出提示
    if (parsedAnalysis && parsedAnalysis.hasHazard && selectedRegulationIds.length === 0) {
      wx.showModal({
        title: '提示',
        content: 'AI分析发现可能存在隐患，但您未选择相关法规。确定继续提交吗？',
        confirmText: '继续提交',
        cancelText: '选择法规',
        success: (res) => {
          if (res.confirm) {
            this.doSubmit()
          } else {
            this.showRegulationPicker()
          }
        }
      })
      return false
    }

    return true
  },

  /**
   * 上传所有图片
   * @returns {Promise<string[]>} 图片URL数组
   */
  async uploadImages() {
    const { images } = this.data
    const urls = []

    for (let i = 0; i < images.length; i++) {
      const img = images[i]

      // 如果已上传，使用已有URL
      if (img.uploaded && img.url) {
        urls.push(img.url)
        continue
      }

      // 添加延迟，避免微信开发工具的并发限制（第一张不需要等待）
      if (i > 0) {
        await new Promise(resolve => setTimeout(resolve, 3000))
      }

      // 更新进度
      wx.showLoading({
        title: `上传图片 ${i + 1}/${images.length}`,
        mask: true
      })

      // 上传图片
      const url = await fileApi.uploadImage(img.path)

      // 更新状态
      img.uploaded = true
      img.url = url
      urls.push(url)
    }

    // 更新图片列表状态
    this.setData({ images })

    return urls
  }
})
