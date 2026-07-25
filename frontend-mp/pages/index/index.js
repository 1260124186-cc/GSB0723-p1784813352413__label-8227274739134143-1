/**
 * 首页
 * 展示功能入口和快捷操作
 */
const app = getApp();
const { get } = require('../../utils/request');
const { checkLogin } = require('../../utils/util');

Page({
  /**
   * 页面的初始数据
   */
  data: {
    // 用户信息
    userInfo: null,
    // 统计数据
    stats: {
      totalCount: 0,
      pendingCount: 0,
      processingCount: 0,
      closedCount: 0
    }
  },

  /**
   * 生命周期函数--监听页面加载
   */
  onLoad() {
    // 不自动登录，只更新已有的登录状态
    this.setData({
      userInfo: app.globalData.userInfo
    });
    // 如果已登录，加载统计数据
    if (app.globalData.token && app.globalData.userInfo) {
      this.loadStats();
    }
  },

  /**
   * 生命周期函数--监听页面显示
   */
  onShow() {
    // 检查登录状态
    const hasToken = app.globalData.token && app.globalData.userInfo;
    
    // 更新用户信息
    this.setData({
      userInfo: hasToken ? app.globalData.userInfo : null
    });
    
    // 如果已登录，刷新统计数据；否则清空统计
    if (hasToken) {
      this.loadStats();
    } else {
      this.setData({
        stats: {
          totalCount: 0,
          pendingCount: 0,
          processingCount: 0,
          closedCount: 0
        }
      });
    }
  },

  /**
   * 加载统计数据
   */
  async loadStats() {
    // 未登录不请求
    if (!app.globalData.token || !app.globalData.userInfo) {
      return;
    }
    
    try {
      // 获取我的隐患列表来统计
      const res = await get('/hazard/list', { size: 1000 }, { loading: false, showError: false });
      const records = res.records || [];
      
      let pendingCount = 0;
      let processingCount = 0;
      let closedCount = 0;
      
      records.forEach(item => {
        if (item.status === 0) pendingCount++;
        else if (item.status >= 1 && item.status <= 4) processingCount++;
        else if (item.status === 5) closedCount++;
      });

      this.setData({
        stats: {
          totalCount: records.length,
          pendingCount,
          processingCount,
          closedCount
        }
      });
    } catch (err) {
      console.error('加载统计数据失败:', err);
    }
  },

  /**
   * 去上报隐患
   */
  async goReport() {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再上报隐患' });
    if (!isLoggedIn) return;
    
    wx.navigateTo({
      url: '/pages/report/report'
    });
  },

  /**
   * 去隐患列表
   */
  async goList(e) {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再查看隐患列表' });
    if (!isLoggedIn) return;
    
    const status = e.currentTarget.dataset.status;
    wx.switchTab({
      url: '/pages/list/list'
    });
  },

  /**
   * 下拉刷新
   */
  onPullDownRefresh() {
    if (app.globalData.token && app.globalData.userInfo) {
      this.loadStats();
    }
    wx.stopPullDownRefresh();
  }
});
