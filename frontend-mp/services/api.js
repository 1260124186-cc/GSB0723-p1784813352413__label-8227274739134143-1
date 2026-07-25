const { get, post, put, del, uploadFile } = require('../utils/request')

const userApi = {
  getInfo() {
    return get('/user/info')
  },
  updateInfo(data) {
    return put('/user/info', data)
  },
  getStatistics() {
    return get('/user/statistics')
  },
  getByLevel(maxLevel) {
    return get('/user/list-by-level', { level: maxLevel })
  }
}

const hazardApi = {
  submit(data) {
    return post('/hazard/submit', data)
  },
  getList(params) {
    return get('/hazard/list', params)
  },
  getMyList(params) {
    return get('/hazard/my', params)
  },
  getDetail(id) {
    return get(`/hazard/detail/${id}`)
  },
  push(id) {
    return post(`/hazard/${id}/push`)
  },
  assign(id, assigneeId) {
    return post(`/hazard/${id}/assign`, { assigneeId })
  },
  rectify(id, data) {
    return post(`/hazard/${id}/rectify`, data)
  },
  review(id, data) {
    return post(`/hazard/${id}/review`, data)
  },
  recheck(id, data) {
    return post(`/hazard/${id}/recheck`, data)
  },
  accept(id, data) {
    return post(`/hazard/${id}/accept`, data)
  },
  getStatistics() {
    return get('/hazard/statistics')
  },
  getActiveShutdownWindows() {
    return get('/hazard/shutdown-windows/active')
  },
  getRecheckRecords(id) {
    return get(`/hazard/${id}/recheck-records`)
  },
  getFollowUps(id) {
    return get(`/hazard/${id}/follow-ups`)
  }
}

const aiApi = {
  analyzeImage(filePath, onProgress) {
    return uploadFile('/ai/analyze', filePath, {
      name: 'file',
      onProgress
    })
  },
  parseAnalysisResult(analysisJson) {
    try {
      let result
      if (typeof analysisJson === 'string') {
        try {
          result = JSON.parse(analysisJson)
        } catch (parseErr) {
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

      const hasHazard = result.hasHazard === true
      const severity = result.severity || 'safe'
      const hazards = result.hazards || []
      const regulations = result.regulations || []

      const hazardList = hazards.map((item, index) => ({
        index: index + 1,
        title: item.title || '安全隐患',
        description: item.description || '',
        suggestion: item.suggestion || ''
      }))

      return {
        hasHazard,
        severity,
        severityText: this.getSeverityText(severity),
        hazardList,
        regulations
      }
    } catch (e) {
      return {
        hasHazard: false,
        severity: 'safe',
        severityText: '安全',
        hazardList: [],
        regulations: []
      }
    }
  },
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

const regulationApi = {
  getList(params = {}) {
    return get('/regulation/list', params)
  },
  getDetail(id) {
    return get(`/regulation/${id}`)
  },
  search(keyword) {
    return get('/regulation/search', { keyword })
  },
  matchByAnalysis(analysisResult) {
    if (analysisResult.regulations && analysisResult.regulations.length > 0) {
      return Promise.resolve(analysisResult.regulations)
    }
    const keywords = extractKeywords(analysisResult.description)
    if (keywords.length === 0) {
      return Promise.resolve([])
    }
    return this.search(keywords.join(' '))
  }
}

function extractKeywords(description) {
  if (!description) return []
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
  return found.slice(0, 5)
}

const fileApi = {
  uploadImage(filePath, onProgress) {
    return uploadFile('/file/upload', filePath, {
      name: 'file',
      onProgress
    })
  },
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

module.exports = {
  userApi,
  hazardApi,
  aiApi,
  regulationApi,
  fileApi
}
