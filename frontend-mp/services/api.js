/**
 * API服务层
 * 统一管理所有后端接口调用
 * 将接口调用从页面逻辑中分离，提高代码可维护性
 *
 * @author hazard-inspection
 * @version 1.0.0
 */

const { get, post, put, del, uploadFile } = require('../utils/request')

// ==================== 用户相关接口 ====================

/**
 * 用户API
 */
const userApi = {
  /**
   * 获取当前用户信息
   * @returns {Promise<Object>} 用户信息
   */
  getInfo() {
    return get('/user/info')
  },

  /**
   * 更新用户信息
   * @param {Object} data 用户信息
   * @returns {Promise<void>}
   */
  updateInfo(data) {
    return put('/user/info', data)
  },

  /**
   * 获取用户统计数据
   * @returns {Promise<Object>} 统计数据
   */
  getStatistics() {
    return get('/user/statistics')
  },

  /**
   * 获取指定层级的用户列表（用于指派整改人）
   * @param {number} maxLevel 最大层级
   * @returns {Promise<Array>} 用户列表
   */
  getByLevel(maxLevel) {
    return get('/user/list-by-level', { level: maxLevel })
  }
}

// ==================== 隐患相关接口 ====================

/**
 * 隐患API
 */
const hazardApi = {
  /**
   * 提交隐患
   * @param {Object} data 隐患数据
   * @param {string} data.description 隐患描述
   * @param {string} data.aiAnalysis AI分析结果
   * @param {string[]} data.imageUrls 图片URL列表
   * @param {number[]} data.regulationIds 关联法规ID列表
   * @returns {Promise<number>} 隐患ID
   */
  submit(data) {
    return post('/hazard/submit', data)
  },

  /**
   * 获取隐患列表
   * @param {Object} params 查询参数
   * @param {number} params.page 页码
   * @param {number} params.size 每页数量
   * @param {number} [params.status] 状态筛选
   * @returns {Promise<Object>} 分页结果
   */
  getList(params) {
    return get('/hazard/list', params)
  },

  /**
   * 获取我的隐患列表
   * @param {Object} params 查询参数
   * @returns {Promise<Object>} 分页结果
   */
  getMyList(params) {
    return get('/hazard/my', params)
  },

  /**
   * 获取隐患详情
   * @param {number} id 隐患ID
   * @returns {Promise<Object>} 隐患详情
   */
  getDetail(id) {
    return get(`/hazard/detail/${id}`)
  },

  /**
   * 推送隐患到下一级
   * @param {number} id 隐患ID
   * @returns {Promise<void>}
   */
  push(id) {
    return post(`/hazard/${id}/push`)
  },

  /**
   * 指派整改人
   * @param {number} id 隐患ID
   * @param {number} assigneeId 被指派人ID
   * @returns {Promise<void>}
   */
  assign(id, assigneeId) {
    return post(`/hazard/${id}/assign`, { assigneeId })
  },

  /**
   * 提交整改
   * @param {number} id 隐患ID
   * @param {Object} data 整改数据
   * @param {string} data.rectifyDesc 整改说明
   * @param {string[]} data.imageUrls 整改图片URL列表
   * @returns {Promise<void>}
   */
  rectify(id, data) {
    return post(`/hazard/${id}/rectify`, data)
  },

  /**
   * 复查
   * @param {number} id 隐患ID
   * @param {Object} data 复查数据
   * @param {boolean} data.passed 是否通过
   * @param {string} [data.remark] 备注
   * @returns {Promise<void>}
   */
  review(id, data) {
    return post(`/hazard/${id}/review`, data)
  },

  /**
   * 验收
   * @param {number} id 隐患ID
   * @param {Object} data 验收数据
   * @param {boolean} data.passed 是否通过
   * @param {string} [data.remark] 备注
   * @returns {Promise<void>}
   */
  accept(id, data) {
    return post(`/hazard/${id}/accept`, data)
  },

  /**
   * 复核(停工窗口高风险隐患，班组长及以上可操作)
   * @param {number} id 隐患ID
   * @param {Object} data 复核数据
   * @param {boolean} data.passed 是否通过
   * @param {string} [data.reason] 不通过原因
   * @returns {Promise<void>}
   */
  recheck(id, data) {
    return post(`/hazard/${id}/recheck`, data)
  },

  /**
   * 获取有效停工窗口列表(提报选用)
   * @returns {Promise<Array>} 停工窗口列表
   */
  getShutdownWindows() {
    return get('/hazard/shutdown-window/list')
  },

  /**
   * 获取隐患统计
   * @returns {Promise<Object>} 统计数据
   */
  getStatistics() {
    return get('/hazard/statistics')
  }
}

// ==================== AI分析接口 ====================

/**
 * AI分析API
 */
const aiApi = {
  /**
   * 分析图片中的安全隐患
   * @param {string} filePath 图片临时路径
   * @param {Function} [onProgress] 进度回调
   * @returns {Promise<Object>} 分析结果
   */
  analyzeImage(filePath, onProgress) {
    return uploadFile('/ai/analyze', filePath, {
      name: 'file',
      onProgress
    })
  },

  /**
   * 解析AI分析结果
   * 后端已经处理好了标准格式，前端直接使用
   * @param {string} analysisJson AI返回的JSON字符串
   * @returns {Object} 解析后的结果
   */
  parseAnalysisResult(analysisJson) {
    try {
      console.log('[AI分析] 原始返回数据:', analysisJson, '类型:', typeof analysisJson)

      let result
      if (typeof analysisJson === 'string') {
        // 尝试解析JSON字符串
        try {
          result = JSON.parse(analysisJson)
        } catch (parseErr) {
          console.error('[AI分析] JSON解析失败，尝试提取JSON:', parseErr)
          // 尝试从字符串中提取JSON
          const jsonMatch = analysisJson.match(/\{[\s\S]*\}/)
          if (jsonMatch) {
            result = JSON.parse(jsonMatch[0])
          } else {
            throw parseErr
          }
        }
      } else {
        result = analysisJson
      }

      console.log('[AI分析] 解析后的对象:', result)

      // 后端返回格式: { hasHazard, severity, hazards, regulations }
      const hasHazard = result.hasHazard === true
      const severity = result.severity || 'safe'
      const hazards = result.hazards || []
      const regulations = result.regulations || []

      console.log('[AI分析] hazards数组:', hazards, '长度:', hazards.length)

      // 构建显示列表（包含标题、描述、建议）
      const hazardList = hazards.map((item, index) => {
        console.log('[AI分析] 处理隐患项:', item)
        return {
          index: index + 1,
          title: item.title || '安全隐患',
          description: item.description || '',
          suggestion: item.suggestion || ''
        }
      })

      const parsed = {
        hasHazard: hasHazard,
        severity: severity,
        severityText: this.getSeverityText(severity),
        hazardList: hazardList,
        regulations: regulations
      }

      console.log('[AI分析] 最终标准化结果:', JSON.stringify(parsed))
      return parsed
    } catch (e) {
      console.error('[AI分析] 解析结果失败:', e, '原始数据:', analysisJson)
      return {
        hasHazard: false,
        severity: 'safe',
        severityText: '安全',
        hazardList: [],
        regulations: []
      }
    }
  },

  /**
   * 获取严重程度文本
   * @param {string} severity 严重程度代码
   * @returns {string} 严重程度文本
   */
  getSeverityText(severity) {
    const map = {
      'high': '高危',
      'medium': '中危',
      'low': '低危',
      'safe': '安全',
      'unknown': '未知'
    }
    return map[severity] || '未知'
  }
}

// ==================== 法规相关接口 ====================

/**
 * 法规API
 */
const regulationApi = {
  /**
   * 获取法规列表
   * @param {Object} [params] 查询参数
   * @param {string} [params.keyword] 关键词
   * @param {string} [params.category] 分类
   * @returns {Promise<Array>} 法规列表
   */
  getList(params = {}) {
    return get('/regulation/list', params)
  },

  /**
   * 根据ID获取法规详情
   * @param {number} id 法规ID
   * @returns {Promise<Object>} 法规详情
   */
  getDetail(id) {
    return get(`/regulation/${id}`)
  },

  /**
   * 搜索法规
   * @param {string} keyword 搜索关键词
   * @returns {Promise<Array>} 法规列表
   */
  search(keyword) {
    return get('/regulation/search', { keyword })
  },

  /**
   * 根据AI分析结果匹配法规
   * @param {Object} analysisResult AI分析结果
   * @returns {Promise<Array>} 匹配的法规列表
   */
  matchByAnalysis(analysisResult) {
    // 如果AI已经返回了法规列表，直接使用
    if (analysisResult.regulations && analysisResult.regulations.length > 0) {
      return Promise.resolve(analysisResult.regulations)
    }

    // 否则根据描述搜索匹配
    const keywords = extractKeywords(analysisResult.description)
    if (keywords.length === 0) {
      return Promise.resolve([])
    }

    return this.search(keywords.join(' '))
  }
}

/**
 * 从描述中提取关键词
 * @param {string} description 描述文本
 * @returns {string[]} 关键词数组
 */
function extractKeywords(description) {
  if (!description) return []

  // 安全相关关键词
  const safetyKeywords = [
    '消防', '灭火', '疏散', '通道', '安全出口',
    '防护', '护具', '安全帽', '手套', '护目镜',
    '泄漏', '腐蚀', '易燃', '易爆', '有毒',
    '电气', '接地', '绝缘', '漏电', '短路',
    '高温', '高压', '压力容器', '特种设备',
    '标识', '警示', '标牌', '安全标志',
    '堵塞', '杂物', '堆放', '整理',
    '违规', '操作', '作业'
  ]

  const found = []
  for (const keyword of safetyKeywords) {
    if (description.includes(keyword)) {
      found.push(keyword)
    }
  }

  return found.slice(0, 5)  // 最多返回5个关键词
}

// ==================== 文件上传接口 ====================

/**
 * 文件API
 */
const fileApi = {
  /**
   * 上传图片
   * @param {string} filePath 图片临时路径
   * @param {Function} [onProgress] 进度回调
   * @returns {Promise<string>} 图片URL
   */
  uploadImage(filePath, onProgress) {
    return uploadFile('/file/upload', filePath, {
      name: 'file',
      onProgress
    })
  },

  /**
   * 批量上传图片
   * @param {string[]} filePaths 图片临时路径数组
   * @param {Function} [onProgress] 进度回调 (index, percent)
   * @returns {Promise<string[]>} 图片URL数组
   */
  async uploadImages(filePaths, onProgress) {
    const urls = []
    for (let i = 0; i < filePaths.length; i++) {
      const url = await this.uploadImage(filePaths[i], (percent) => {
        if (onProgress) {
          onProgress(i, percent)
        }
      })
      urls.push(url)
    }
    return urls
  }
}

// 导出所有API
module.exports = {
  userApi,
  hazardApi,
  aiApi,
  regulationApi,
  fileApi
}
