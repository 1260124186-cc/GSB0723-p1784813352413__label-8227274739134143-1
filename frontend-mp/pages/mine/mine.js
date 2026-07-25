/**
 * 我的页面
 */
const app = getApp();
const { getLevelText } = require('../../utils/util');

Page({
  /**
   * 页面的初始数据
   */
  data: {
    userInfo: null
  },

  /**
   * 生命周期函数--监听页面显示
   */
  onShow() {
    // 检查登录状态，未登录则清空用户信息
    const hasToken = app.globalData.token && app.globalData.userInfo;
    this.setData({
      userInfo: hasToken ? app.globalData.userInfo : null
    });
  },

  /**
   * 点击头像或昵称区域
   */
  handleAvatarTap() {
    if (!this.data.userInfo) {
      this.handleLogin();
    }
  },

  /**
   * 登录/刷新用户信息
   */
  handleLogin() {
    const that = this;
    wx.showLoading({ title: '登录中...', mask: true });
    
    app.login().then(user => {
      wx.hideLoading();
      that.setData({
        userInfo: app.globalData.userInfo
      });
      wx.showToast({
        title: '登录成功',
        icon: 'success'
      });
    }).catch(err => {
      wx.hideLoading();
      console.error('登录失败:', err);
      wx.showToast({
        title: typeof err === 'string' ? err : '登录失败',
        icon: 'none',
        duration: 2000
      });
    });
  },

  /**
   * 检查登录状态，未登录则提示
   * @returns {boolean} 是否已登录
   */
  checkLoginStatus() {
    if (!app.globalData.token || !app.globalData.userInfo) {
      wx.showModal({
        title: '提示',
        content: '请先登录后再操作',
        confirmText: '去登录',
        cancelText: '取消',
        success: (res) => {
          if (res.confirm) {
            this.handleLogin();
          }
        }
      });
      return false;
    }
    return true;
  },

  /**
   * 查看隐患列表
   */
  goHazardList() {
    if (!this.checkLoginStatus()) return;
    wx.switchTab({
      url: '/pages/list/list'
    });
  },

  /**
   * 联系客服
   */
  contactService() {
    wx.showModal({
      title: '联系管理员',
      content: '如有问题,请联系系统管理员',
      showCancel: false
    });
  },

  /**
   * 关于系统
   */
  showAbout() {
    wx.showModal({
      title: '关于系统',
      content: '隐患排查系统 v1.0.0\n\n适用于石油、医药化工行业的安全隐患排查管理',
      showCancel: false
    });
  }
});
