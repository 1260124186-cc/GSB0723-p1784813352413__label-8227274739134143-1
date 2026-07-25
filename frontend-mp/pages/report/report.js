const { hazardApi, aiApi, regulationApi, fileApi } = require('../../services/api')
const { requestBeforeAction } = require('../../services/subscribe')
const { showSuccess, showError, showConfirm, checkLogin } = require('../../utils/util')

Page({
  data: {
    images: [],
    maxImages: 9,

    analyzing: false,
    analysisResult: null,
    parsedAnalysis: null,
    analysisProgress: 0,
    currentAnalyzingIndex: 0,
    totalAnalyzingCount: 0,

    regulations: [],
    selectedRegulationIds: [],

    description: '',
    maxDescLength: 500,
    submitting: false,

    shutdownMode: false,
    windowOptions: [],
    selectedWindowIndex: -1,
    areaLevelOptions: ['甲类区域', '乙类区域', '丙类区域', '公用工程'],
    areaLevelIndex: -1,
    categoryOptions: ['动火作业隔离不到位', '临时用电不规范', '盲板抽堵标识不一致', '受限空间监护缺失'],
    categoryIndex: -1,
    checkPoint: '',
    deadlineText: '',
    customDeadlineHours: null,
    defaultDeadlineHours: 24
  },

  async onLoad() {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再上报隐患' })
    if (!isLoggedIn) {
      wx.navigateBack()
      return
    }
    this.loadRegulations()
    this.loadShutdownWindows()
  },

  onShow() {},

  onUnload() {
    const { resetUploadQueue } = require('../../utils/request')
    resetUploadQueue()
  },

  async loadShutdownWindows() {
    try {
      const windows = await hazardApi.getActiveShutdownWindows()
      this.setData({ windowOptions: windows || [] })
    } catch (e) {
      console.error('加载停工窗口失败:', e)
    }
  },

  switchToNormal() {
    this.setData({ shutdownMode: false })
  },

  async switchToShutdown() {
    this.setData({ shutdownMode: true })
    if (this.data.windowOptions.length === 0) {
      await this.loadShutdownWindows()
    }
  },

  onWindowChange(e) {
    const index = parseInt(e.detail.value)
    this.setData({ selectedWindowIndex: index })
    this.updateDeadline()
  },

  onAreaLevelChange(e) {
    const index = parseInt(e.detail.value)
    this.setData({ areaLevelIndex: index })
    this.updateDeadline()
  },

  onCategoryChange(e) {
    const index = parseInt(e.detail.value)
    this.setData({ categoryIndex: index })
  },

  onCheckPointInput(e) {
    this.setData({ checkPoint: e.detail.value })
  },

  onCustomHoursInput(e) {
    const val = e.detail.value
    const hours = val ? parseInt(val) : null
    this.setData({ customDeadlineHours: hours })
    this.updateDeadline()
  },

  getDefaultHours(areaLevelIndex) {
    switch (areaLevelIndex) {
      case 0: return 4
      case 1: return 8
      case 2: return 24
      case 3: return 24
      default: return 24
    }
  },

  updateDeadline() {
    const { areaLevelIndex, selectedWindowIndex } = this.data
    if (areaLevelIndex < 0 || selectedWindowIndex < 0) {
      this.setData({ deadlineText: '' })
      return
    }
    const now = new Date()
    const hour = now.getHours()
    const defaultHours = this.getDefaultHours(areaLevelIndex)
    const isNightShift = areaLevelIndex === 3 && (hour >= 22 || hour < 6)
    const customH = this.data.customDeadlineHours
    let deadline = new Date(now)

    if (customH && customH > 0) {
      deadline.setHours(deadline.getHours() + customH)
    } else if (areaLevelIndex === 3 && isNightShift) {
      if (hour >= 22) deadline.setDate(deadline.getDate() + 1)
      deadline.setHours(10, 0, 0, 0)
    } else {
      deadline.setHours(deadline.getHours() + defaultHours)
    }

    this.setData({ defaultDeadlineHours: isNightShift ? 0 : defaultHours })

    const pad = n => String(n).padStart(2, '0')
    const text = `${pad(deadline.getMonth()+1)}-${pad(deadline.getDate())} ${pad(deadline.getHours())}:${pad(deadline.getMinutes())}`
    this.setData({ deadlineText: text })
  },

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
        const newImages = res.tempFiles.map(file => ({
          path: file.tempFilePath,
          size: file.size,
          uploaded: false,
          url: ''
        }))
        this.setData({ images: [...images, ...newImages] })
      },
      fail: (err) => {
        if (!err.errMsg.includes('cancel')) {
          showError('选择图片失败')
        }
      }
    })
  },

  previewImage(e) {
    const { index } = e.currentTarget.dataset
    const { images } = this.data
    wx.previewImage({
      current: images[index].path,
      urls: images.map(img => img.path)
    })
  },

  deleteImage(e) {
    const { index } = e.currentTarget.dataset
    const { images } = this.data
    images.splice(index, 1)
    this.setData({ images })
    if (this.data.parsedAnalysis && images.length > 0) {
      showConfirm('图片已删除，是否重新分析？').then(confirm => {
        if (confirm) this.startAiAnalysis()
      })
    } else if (images.length === 0) {
      this.setData({ analysisResult: null, parsedAnalysis: null })
    }
  },

  async startAiAnalysis() {
    const { images, analyzing } = this.data
    if (analyzing) return
    if (images.length === 0) { showError('请先选择图片'); return }

    this.setData({
      analyzing: true, analysisProgress: 0, analysisResult: null,
      parsedAnalysis: null, currentAnalyzingIndex: 0, totalAnalyzingCount: images.length
    })

    try {
      const allHazards = []
      const allRegulations = []
      let hasAnyHazard = false
      let highestSeverity = 'safe'

      for (let i = 0; i < images.length; i++) {
        this.setData({ currentAnalyzingIndex: i + 1, analysisProgress: Math.floor((i / images.length) * 100) })
        if (i > 0) await new Promise(resolve => setTimeout(resolve, 3000))

        const result = await aiApi.analyzeImage(images[i].path)
        const parsed = aiApi.parseAnalysisResult(result)

        if (parsed.hasHazard) {
          hasAnyHazard = true
          if (parsed.hazardList) {
            for (const item of parsed.hazardList) {
              const isDuplicate = allHazards.some(h => h.description && item.description && h.description === item.description)
              if (!isDuplicate && item.description) {
                allHazards.push({ title: item.title || '安全隐患', description: item.description, suggestion: item.suggestion || '' })
              }
            }
          }
          if (parsed.regulations) {
            for (const reg of parsed.regulations) {
              const regName = typeof reg === 'string' ? reg : (reg.name || reg.title || '')
              if (regName && !allRegulations.includes(regName)) allRegulations.push(regName)
            }
          }
          if (parsed.severity === 'high') highestSeverity = 'high'
          else if (parsed.severity === 'medium' && highestSeverity !== 'high') highestSeverity = 'medium'
          else if (parsed.severity === 'low' && highestSeverity === 'safe') highestSeverity = 'low'
        }
      }

      const numberedHazards = allHazards.map((item, index) => ({ ...item, index: index + 1 }))
      const finalParsed = {
        hasHazard: hasAnyHazard,
        severity: hasAnyHazard ? highestSeverity : 'safe',
        severityText: hasAnyHazard ? aiApi.getSeverityText(highestSeverity) : '安全',
        hazardList: numberedHazards,
        regulations: allRegulations
      }

      this.setData({ analyzing: false, analysisProgress: 100, analysisResult: JSON.stringify(finalParsed), parsedAnalysis: finalParsed })

      if (allRegulations.length > 0) await this.autoSelectRegulations(allRegulations)
      showSuccess(hasAnyHazard ? '分析完成' : '未检测到隐患')
    } catch (err) {
      console.error('[AI分析] 失败:', err)
      this.setData({ analyzing: false, analysisProgress: 0, currentAnalyzingIndex: 0, totalAnalyzingCount: 0 })
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      await showErrorWithRetry(parseErrorMessage(err), () => this.startAiAnalysis(), { title: 'AI分析失败', retryText: '重新分析' })
    }
  },

  async autoSelectRegulations(aiRegulations) {
    try {
      const { regulations } = this.data
      const selectedIds = []
      for (const aiReg of aiRegulations) {
        const aiRegName = typeof aiReg === 'string' ? aiReg : (aiReg.title || aiReg.name || aiReg.code || '')
        if (!aiRegName) continue
        const matched = regulations.find(reg => {
          if (reg.code === aiRegName || reg.title === aiRegName) return true
          if (reg.title && reg.title.includes(aiRegName)) return true
          if (aiRegName && reg.title && aiRegName.includes(reg.title)) return true
          return false
        })
        if (matched && !selectedIds.includes(matched.id)) selectedIds.push(matched.id)
      }
      if (selectedIds.length > 0) {
        const updatedRegulations = regulations.map(reg => ({ ...reg, selected: selectedIds.includes(reg.id) }))
        this.setData({ selectedRegulationIds: selectedIds, regulations: updatedRegulations })
      }
    } catch (e) { console.error('[法规匹配] 失败:', e) }
  },

  async loadRegulations() {
    try {
      const regulations = await regulationApi.getList()
      const formattedRegulations = (regulations || []).map(reg => ({ ...reg, id: Number(reg.id), selected: false }))
      this.setData({ regulations: formattedRegulations })
    } catch (err) {
      wx.showToast({ title: '法规加载失败', icon: 'none' })
    }
  },

  toggleRegulation(e) {
    const id = Number(e.currentTarget.dataset.id)
    let { selectedRegulationIds, regulations } = this.data
    selectedRegulationIds = selectedRegulationIds.map(Number)
    const index = selectedRegulationIds.indexOf(id)
    if (index === -1) selectedRegulationIds.push(id)
    else selectedRegulationIds.splice(index, 1)
    const updatedRegulations = regulations.map(reg => ({ ...reg, selected: selectedRegulationIds.includes(reg.id) }))
    this.setData({ selectedRegulationIds: [...selectedRegulationIds], regulations: updatedRegulations })
  },

  inputDescription(e) {
    this.setData({ description: e.detail.value })
  },

  validateForm() {
    const { images, description, shutdownMode, selectedWindowIndex, areaLevelIndex, categoryIndex, checkPoint } = this.data

    if (shutdownMode) {
      if (selectedWindowIndex < 0) { showError('请选择停工窗口'); return false }
      if (areaLevelIndex < 0) { showError('请选择区域等级'); return false }
      if (categoryIndex < 0) { showError('请选择隐患分类'); return false }
      if (!checkPoint || checkPoint.trim().length < 2) { showError('请输入检查点位'); return false }
    }

    if (images.length === 0) { showError('请至少选择一张图片'); return false }
    if (!description || description.trim().length < 10) { showError('请输入至少10个字的隐患描述'); return false }
    return true
  },

  async submit() {
    if (!this.validateForm()) return
    await requestBeforeAction('提交隐患')
    const confirmed = await showConfirm('确定提交此隐患吗？')
    if (!confirmed) return

    this.setData({ submitting: true })

    try {
      wx.showLoading({ title: '上传图片中...', mask: true })
      const imageUrls = await this.uploadImages()

      const submitData = {
        description: this.data.description,
        aiAnalysis: this.data.analysisResult || '',
        imageUrls: imageUrls,
        regulationIds: this.data.selectedRegulationIds
      }

      if (this.data.shutdownMode) {
        const win = this.data.windowOptions[this.data.selectedWindowIndex]
        submitData.shutdownWindowId = win.id
        submitData.windowNo = win.windowNo
        submitData.deviceCode = win.deviceCode
        submitData.areaLevel = this.data.areaLevelIndex + 1
        submitData.shutdownCategory = this.data.categoryIndex + 1
        submitData.checkPoint = this.data.checkPoint
        if (this.data.customDeadlineHours && this.data.customDeadlineHours > 0) {
          submitData.customDeadlineHours = this.data.customDeadlineHours
        }
      }

      wx.showLoading({ title: '提交中...', mask: true })
      const hazardId = await hazardApi.submit(submitData)

      wx.hideLoading()
      showSuccess('提交成功')

      setTimeout(() => {
        wx.redirectTo({ url: `/pages/detail/detail?id=${hazardId}` })
      }, 1500)
    } catch (err) {
      wx.hideLoading()
      console.error('[提交隐患] 失败:', err)
      const { parseErrorMessage, showErrorWithRetry } = require('../../utils/util')
      await showErrorWithRetry(parseErrorMessage(err), () => this.submit(), { title: '提交失败', retryText: '重新提交' })
    } finally {
      this.setData({ submitting: false })
    }
  },

  async uploadImages() {
    const { images } = this.data
    const urls = []
    for (let i = 0; i < images.length; i++) {
      const img = images[i]
      if (img.uploaded && img.url) { urls.push(img.url); continue }
      if (i > 0) await new Promise(resolve => setTimeout(resolve, 3000))
      wx.showLoading({ title: `上传图片 ${i + 1}/${images.length}`, mask: true })
      const url = await fileApi.uploadImage(img.path)
      img.uploaded = true; img.url = url; urls.push(url)
    }
    this.setData({ images })
    return urls
  }
})
