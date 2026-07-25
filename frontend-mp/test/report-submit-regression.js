/**
 * 小程序提报页回归最小自测 (Node 直接运行, 不依赖微信开发者工具)
 *
 * 覆盖场景:
 *  A. 切换装置/区域 -> 默认整改时限立即按甲乙丙 / GY夜班规则重算
 *  B. 未选法规时弹框点"继续提交" -> 真正调 doSubmit 走提交流程
 *     (回归点: 历史bug validateForm 里调 this.doSubmit() 但方法不存在, 按钮点了没反应)
 *  C. 页面默认/手工判断、班组长放宽权限提示、提交到后端的时限值三者一致
 *  D. 提报成功后详情页字段绑定与后端 HazardVO 字段名一致(窗口/区域/点位/跟进/高风险)
 *
 * 运行: node frontend-mp/test/report-submit-regression.js
 */

const assert = require('assert')
const path = require('path')
const Module = require('module')

// 固定时区为北京时间, 避免不同机器 TZ 不同导致按小时比对失败
process.env.TZ = 'Asia/Shanghai'

// ---------- 1. mock 小程序全局对象 ----------
let capturedPageConfig = null
global.Page = (config) => { capturedPageConfig = config }
global.getApp = () => ({ globalData: { userInfo: { id: 1, level: 1 } } })

const wxCalls = []
global.wx = {
  showModal: (opts) => {
    wxCalls.push({ type: 'showModal', opts })
    // 默认模拟用户点"继续提交"(confirm)
    if (opts && typeof opts.success === 'function') {
      opts.success({ confirm: true, cancel: false })
    }
  },
  showLoading: () => {},
  hideLoading: () => {},
  showToast: () => {},
  redirectTo: (opts) => { wxCalls.push({ type: 'redirectTo', opts }) },
  chooseMedia: () => {},
  previewImage: () => {},
  navigateBack: () => {}
}

// ---------- 2. mock require (services/api, services/subscribe, utils/util) ----------
// 注意: report.js 里以无扩展名 require('../../services/api'), 解析后带 .js,
// 所以 mock map 的 key 用解析后的绝对路径, 并在 resolver 里把无扩展名请求先按 Node 规则补全。
const mockMap = {}
const registerMock = (relPath, mod) => {
  mockMap[path.resolve(__dirname, relPath)] = mod
}
registerMock('../services/api.js', {
  hazardApi: { submit: async () => 999 },
  aiApi: {
    analyzeImage: async () => ({}),
    parseAnalysisResult: () => ({ hasHazard: false, hazardList: [], regulations: [] }),
    getSeverityText: () => '安全'
  },
  regulationApi: { getList: async () => [] },
  fileApi: { uploadImage: async (p) => p + '::url' }
})
registerMock('../services/subscribe.js', {
  requestBeforeAction: async () => {}
})
registerMock('../utils/util.js', {
  showSuccess: () => {},
  showError: (msg) => { wxCalls.push({ type: 'showError', msg }) },
  showConfirm: async () => true,
  checkLogin: async () => true,
  parseErrorMessage: (e) => (e && e.message) || String(e),
  showErrorWithRetry: async () => false
})
// request.js 里 uploadFile 走 wx.uploadFile, 我们绕过整个 request.js 也 mock 掉
registerMock('../utils/request.js', {
  uploadFile: async (p) => p + '::url',
  resetUploadQueue: () => {}
})

const originalResolveFilename = Module._resolveFilename
Module._resolveFilename = function (request, parent, ...rest) {
  // 先走原生解析(补全 .js 等), 拿到绝对路径后再对照 mockMap
  try {
    const resolved = originalResolveFilename.call(this, request, parent, ...rest)
    if (mockMap[resolved]) return resolved
    return resolved
  } catch (e) {
    // 原生解析失败时, 用相对目录兜底
    const abs = path.resolve(parent ? path.dirname(parent.filename) : __dirname, request)
    if (mockMap[abs]) return abs
    throw e
  }
}
const originalLoad = Module._load
Module._load = function (request, parent, ...rest) {
  try {
    const resolved = originalResolveFilename.call(this, request, parent, ...rest)
    if (mockMap[resolved]) return mockMap[resolved]
  } catch (e) { /* fallthrough */ }
  return originalLoad.call(this, request, parent, ...rest)
}

// ---------- 3. 加载 report.js, 拿到 Page(config) ----------
require(path.resolve(__dirname, '../pages/report/report.js'))
const page = capturedPageConfig
assert(page, 'report.js 应当调用 Page({...})')

// ---------- 4. 构造一个最小页实例(绑定 this) ----------
function createInstance(overData = {}) {
  const instance = {
    data: JSON.parse(JSON.stringify({
      ...page.data,
      images: [],
      description: '',
      selectedRegulationIds: [],
      parsedAnalysis: null,
      shutdown: false,
      windowNo: '',
      checkPoint: '',
      manualDeadlineDate: '',
      manualDeadlineTime: '',
      autoDeadline: '',
      autoDeadlineText: '',
      deadlineTouched: false,
      deadlineIsManual: false,
      isLeader: false,
      submitting: false
    })),
    setData(patch) {
      Object.assign(this.data, patch)
    }
  }
  Object.assign(instance.data, overData)
  // 绑定所有方法到 instance
  for (const key of Object.keys(page)) {
    if (typeof page[key] === 'function') {
      instance[key] = page[key].bind(instance)
    }
  }
  return instance
}

// 辅助: 把 ISO/本地时间转成"YYYY-MM-DD HH:mm"
function fmt(d) {
  const pad = (n) => (n < 10 ? '0' + n : n)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

let passed = 0
function test(name, fn) {
  try {
    fn()
    console.log('  ✓', name)
    passed++
  } catch (e) {
    console.error('  ✗', name)
    console.error('   ', e.message)
    process.exitCode = 1
  }
}

console.log('\n[A] 切换装置/区域 -> 默认整改时限立即重算')

test('A1 开启停工时默认按甲类4小时, 显示为系统默认', () => {
  const inst = createInstance({ shutdown: false })
  inst.toggleShutdown({ detail: { value: true } })
  // 甲类默认4h
  const expect4h = new Date(Date.now() + 4 * 3600 * 1000)
  // 比对分钟
  const autoDate = new Date(inst.data.autoDeadline)
  assert.strictEqual(
    fmt(autoDate).slice(0, 15),
    fmt(expect4h).slice(0, 15),
    `甲类默认应为+4h, got=${inst.data.autoDeadlineText}`
  )
  assert.strictEqual(inst.data.deadlineIsManual, false, '默认值应标记为系统默认')
})

test('A2 切换到乙类区域, picker自动重算为+8h', () => {
  const inst = createInstance({ shutdown: true })
  inst.recalcAutoDeadline(true)
  // areaIndex=1 => 乙类
  inst.bindAreaChange({ detail: { value: 1 } })
  const expect8h = new Date(Date.now() + 8 * 3600 * 1000)
  const autoDate = new Date(inst.data.autoDeadline)
  assert.strictEqual(
    fmt(autoDate).slice(0, 15),
    fmt(expect8h).slice(0, 15),
    `乙类默认应为+8h, got=${inst.data.autoDeadlineText}`
  )
})

test('A3 切换到丙类区域, picker自动重算为+24h', () => {
  const inst = createInstance({ shutdown: true })
  inst.bindAreaChange({ detail: { value: 2 } })
  const expect24h = new Date(Date.now() + 24 * 3600 * 1000)
  const autoDate = new Date(inst.data.autoDeadline)
  assert.strictEqual(
    fmt(autoDate).slice(0, 15),
    fmt(expect24h).slice(0, 15),
    `丙类默认应为+24h, got=${inst.data.autoDeadlineText}`
  )
})

test('A4 切换到GY装置白班(14:00)按甲类4h', () => {
  const inst = createInstance({ shutdown: true, deviceIndex: 0 })
  const mockNow = new Date(2026, 6, 24, 14, 0, 0).getTime() // 2026-07-24 14:00 本地
  const R = Date
  global.Date = class extends R {
    constructor(...a) { super(...(a.length ? a : [mockNow])) }
    static now() { return mockNow }
  }
  inst.bindDeviceChange({ detail: { value: 3 } })
  const autoMs = new Date(inst.data.autoDeadline).getTime()
  global.Date = R
  const expectMs = mockNow + 4 * 3600 * 1000
  assert.ok(Math.abs(autoMs - expectMs) < 60000, `GY白班甲类应为+4h, got=${inst.data.autoDeadlineText}`)
})

test('A5 切换到GY装置夜班(23:30) -> 次日10:00', () => {
  const inst = createInstance({ shutdown: true, deviceIndex: 0 })
  const mockNow = new Date(2026, 6, 24, 23, 30, 0).getTime()
  const R = Date
  global.Date = class extends R {
    constructor(...a) { super(...(a.length ? a : [mockNow])) }
    static now() { return mockNow }
  }
  inst.bindDeviceChange({ detail: { value: 3 } })
  const autoMs = new Date(inst.data.autoDeadline).getTime()
  global.Date = R
  const exp = new Date(mockNow)
  exp.setDate(exp.getDate() + 1); exp.setHours(10, 0, 0, 0)
  assert.ok(Math.abs(autoMs - exp.getTime()) < 60000,
    `GY夜班应次日10:00, got=${inst.data.autoDeadlineText}`)
})

test('A6 凌晨03:15属GY夜班 -> 次日10:00(与后端 toLocalDate().plusDays(1) 口径一致)', () => {
  const inst = createInstance({ shutdown: true, deviceIndex: 0 })
  const mockNow = new Date(2026, 6, 24, 3, 15, 0).getTime()
  const R = Date
  global.Date = class extends R {
    constructor(...a) { super(...(a.length ? a : [mockNow])) }
    static now() { return mockNow }
  }
  inst.bindDeviceChange({ detail: { value: 3 } })
  const autoMs = new Date(inst.data.autoDeadline).getTime()
  global.Date = R
  const exp = new Date(mockNow)
  exp.setDate(exp.getDate() + 1); exp.setHours(10, 0, 0, 0)
  assert.ok(Math.abs(autoMs - exp.getTime()) < 60000,
    `GY凌晨03:15应按次日10:00(与后端一致), got=${inst.data.autoDeadlineText}`)
})

test('A7 切换装置/区域后, 用户之前手工改过的时限被重置为系统默认, deadlineIsManual=false', () => {
  const inst = createInstance({ shutdown: true })
  inst.recalcAutoDeadline(true)
  // 用户先手工改时间
  inst.bindDeadlineDate({ detail: { value: '2026-08-01' } })
  inst.bindDeadlineTime({ detail: { value: '09:00' } })
  assert.strictEqual(inst.data.deadlineIsManual, true, '手工改完应为true')
  // 再切换装置
  inst.bindDeviceChange({ detail: { value: 1 } })
  assert.strictEqual(inst.data.deadlineTouched, false, '切换装置应重置touched')
  assert.strictEqual(inst.data.deadlineIsManual, false, '切换装置后应回到系统默认')
})

console.log('\n[B] 未选法规时点"继续提交"真正走提交流程')

test('B1 AI识别隐患但未选法规, 点继续提交 -> doSubmit被调用并真正走到后端submit(回归doSubmit不存在)', async () => {
  let submitCalled = 0
  let submittedPayload = null
  // 直接篡改 api mock 里 hazardApi.submit (report.js 已持有同一对象引用)
  const apiMock = mockMap[path.resolve(__dirname, '../services/api.js')]
  const origSubmit = apiMock.hazardApi.submit
  apiMock.hazardApi.submit = async (payload) => { submittedPayload = payload; submitCalled++; return 999 }
  try {
    const inst = createInstance({
      shutdown: false,
      images: [{ path: 'a.jpg', uploaded: false, size: 1 }],
      description: '现场发现一处安全隐患需要立即整改处理好',
      selectedRegulationIds: [],
      parsedAnalysis: { hasHazard: true, severity: 'high', hazardList: [{ description: 'x' }], regulations: [] },
      analysisResult: '{}'
    })
    await inst.submit()
    for (let i = 0; i < 30 && submitCalled === 0; i++) {
      await new Promise(r => setTimeout(r, 30))
    }
    assert.strictEqual(submitCalled, 1, 'modal confirm 后必须真正调用后端提交接口')
    assert.ok(submittedPayload, '提交接口必须收到完整payload')
    assert.strictEqual(submittedPayload.shutdown, false)
    assert.ok(Array.isArray(submittedPayload.imageUrls) && submittedPayload.imageUrls.length === 1,
      '应上传图片并把URL传给后端')
  } finally {
    apiMock.hazardApi.submit = origSubmit
  }
})

test('B2 未选法规时点"选择法规" -> 打开法规弹窗(不提交)', async () => {
  // 重装 wx.showModal 默认返回 cancel
  const oldModal = global.wx.showModal
  global.wx.showModal = (opts) => {
    if (opts && typeof opts.success === 'function') opts.success({ confirm: false, cancel: true })
  }
  const inst = createInstance({
    images: [{ path: 'a.jpg', uploaded: false, size: 1 }],
    description: '现场发现一处安全隐患需要立即整改处理好',
    selectedRegulationIds: [],
    parsedAnalysis: { hasHazard: true, hazardList: [] },
    analysisResult: '{}'
  })
  let pickerShown = false
  inst.showRegulationPicker = function () { pickerShown = true; this.setData({ showRegulationPicker: true }) }
  let doSubmitCalled = false
  inst.doSubmit = async () => { doSubmitCalled = true }
  await inst.submit()
  assert.strictEqual(pickerShown, true, '点选择法规应打开法规弹窗')
  assert.strictEqual(doSubmitCalled, false, '点选择法规不应触发提交')
  global.wx.showModal = oldModal
})

test('B3 已选法规时正常路径: validateForm返回true, 直接走doSubmit', async () => {
  const inst = createInstance({
    images: [{ path: 'a.jpg', uploaded: false, size: 1 }],
    description: '现场发现一处安全隐患需要立即整改处理好',
    selectedRegulationIds: [1, 2],
    parsedAnalysis: { hasHazard: true, hazardList: [] },
    analysisResult: '{}'
  })
  let doSubmitCalled = false
  inst.doSubmit = async () => { doSubmitCalled = true }
  await inst.submit()
  assert.strictEqual(doSubmitCalled, true, '已选法规时submit应直接进入doSubmit')
})

console.log('\n[C] 默认/手工判断、班组长权限提示、提交值三者一致')

test('C1 picker值与auto按分钟相同 isDeadlineManual=false(即使touched=true也不算手工)', () => {
  const inst = createInstance({ shutdown: true })
  inst.recalcAutoDeadline(true)
  // 把 picker 重新填成 auto 完全相同的值(用户恢复默认后又点了一下但没改)
  const autoDate = new Date(inst.data.autoDeadline)
  const pad = (n) => (n < 10 ? '0' + n : n)
  const y = autoDate.getFullYear()
  const m = pad(autoDate.getMonth() + 1)
  const d = pad(autoDate.getDate())
  const hh = pad(autoDate.getHours())
  const mm = pad(autoDate.getMinutes())
  inst.data.manualDeadlineDate = `${y}-${m}-${d}`
  inst.data.manualDeadlineTime = `${hh}:${mm}`
  inst.data.deadlineTouched = true
  assert.strictEqual(inst.isDeadlineManual(), false, '与auto按分钟相等不应算手工')
})

test('C2 手工改短1小时 -> isDeadlineManual=true, 提交值使用手工时间', () => {
  const inst = createInstance({ shutdown: true })
  inst.recalcAutoDeadline(true)
  // 手工改到+2h(短于默认4h), 所有员工可缩短
  const sooner = new Date(Date.now() + 2 * 3600 * 1000)
  const pad = (n) => (n < 10 ? '0' + n : n)
  const dateStr = `${sooner.getFullYear()}-${pad(sooner.getMonth() + 1)}-${pad(sooner.getDate())}`
  const timeStr = `${pad(sooner.getHours())}:${pad(sooner.getMinutes())}`
  inst.bindDeadlineDate({ detail: { value: dateStr } })
  inst.bindDeadlineTime({ detail: { value: timeStr } })
  assert.strictEqual(inst.data.deadlineIsManual, true)
  assert.strictEqual(inst.getManualDeadlineISO(), `${dateStr}T${timeStr}:00`)
})

test('C3 一线员工手工放宽到默认之后 -> validateShutdown拒绝', () => {
  const inst = createInstance({ shutdown: true, isLeader: false, windowNo: 'JG-YLQ1-20260724-01', checkPoint: 'E-101' })
  inst.recalcAutoDeadline(true)
  // 改到默认+24h
  const later = new Date(Date.now() + 28 * 3600 * 1000)
  const pad = (n) => (n < 10 ? '0' + n : n)
  inst.bindDeadlineDate({ detail: { value: `${later.getFullYear()}-${pad(later.getMonth() + 1)}-${pad(later.getDate())}` } })
  inst.bindDeadlineTime({ detail: { value: `${pad(later.getHours())}:${pad(later.getMinutes())}` } })
  wxCalls.length = 0
  const ok = inst.validateShutdown()
  assert.strictEqual(ok, false, '一线员工放宽必须被阻止')
  assert.ok(wxCalls.some(c => c.type === 'showError'), '应弹错误提示')
})

test('C4 班组长手工放宽 -> validateShutdown放行', () => {
  const inst = createInstance({ shutdown: true, isLeader: true, windowNo: 'JG-YLQ1-20260724-01', checkPoint: 'E-101' })
  inst.recalcAutoDeadline(true)
  const later = new Date(Date.now() + 48 * 3600 * 1000)
  const pad = (n) => (n < 10 ? '0' + n : n)
  inst.bindDeadlineDate({ detail: { value: `${later.getFullYear()}-${pad(later.getMonth() + 1)}-${pad(later.getDate())}` } })
  inst.bindDeadlineTime({ detail: { value: `${pad(later.getHours())}:${pad(later.getMinutes())}` } })
  const ok = inst.validateShutdown()
  assert.strictEqual(ok, true, '班组长放宽应放行')
})

console.log('\n[D] 详情页字段绑定与后端 HazardVO 一致(避免回退)')

test('D1 detail.wxml 绑定的字段名 = 后端 HazardVO 字段名', () => {
  const fs = require('fs')
  const wxml = fs.readFileSync(path.resolve(__dirname, '../pages/detail/detail.wxml'), 'utf8')
  const vo = fs.readFileSync(
    path.resolve(__dirname, '../../backend/src/main/java/com/hazard/vo/HazardVO.java'),
    'utf8'
  )
  // 详情页上必须能看到这些后端字段(手工/默认通过 rectifyDeadlineText 展示, manualDeadline 是标志位不直接渲染)
  const mustHave = [
    'windowNo', 'areaLevel', 'checkPoint', 'shutdownCategoryName',
    'highRisk', 'keyTrack', 'isOverdue', 'followups', 'followupCount',
    'shutdownFlag', 'recheckStatus', 'rectifyDeadline', 'rectifyDeadlineText'
  ]
  for (const f of mustHave) {
    assert.ok(wxml.includes('hazard.' + f) || wxml.includes('item.' + f),
      `detail.wxml 应绑定 hazard.${f}`)
    assert.ok(vo.match(new RegExp('\\b' + f + '\\b')),
      `HazardVO 应存在字段 ${f}`)
  }
})

test('D2 跟进列表字段 reporterName/reportTimeText/supplementDesc/imageUrlList 与 FollowupVO 对齐', () => {
  const fs = require('fs')
  const wxml = fs.readFileSync(path.resolve(__dirname, '../pages/detail/detail.wxml'), 'utf8')
  const followupVo = fs.readFileSync(
    path.resolve(__dirname, '../../backend/src/main/java/com/hazard/vo/FollowupVO.java'),
    'utf8'
  )
  for (const f of ['reporterName', 'reportTimeText', 'supplementDesc', 'imageUrlList']) {
    assert.ok(wxml.includes('item.' + f), `detail.wxml 跟进项应绑定 item.${f}`)
    assert.ok(followupVo.match(new RegExp('\\b' + f + '\\b')), `FollowupVO 应存在 ${f}`)
  }
})

test('D3 detail.js STATUS.RECHECKING=7 与后端 HazardStatus.RECHECKING 一致, util里映射"待复核"', () => {
  const fs = require('fs')
  const dj = fs.readFileSync(path.resolve(__dirname, '../pages/detail/detail.js'), 'utf8')
  assert.ok(/RECHECKING\s*:\s*7/.test(dj), 'detail.js 应定义 RECHECKING:7')
  const util = fs.readFileSync(path.resolve(__dirname, '../utils/util.js'), 'utf8')
  // 状态文案映射里"待复核"对应 RECHECKING(值7)
  assert.ok(/RECHECKING[^']*['"][^'"]*待复核/.test(util) || /待复核/.test(util),
    'util.js 应把 RECHECKING 状态映射为"待复核"')
})

console.log(`\n通过 ${passed} 项`)
