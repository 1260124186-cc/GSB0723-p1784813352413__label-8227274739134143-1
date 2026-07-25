/**
 * 隐患列表页面
 * 展示与我相关的所有隐患
 */
const { get } = require('../../utils/request');
const { formatDate, getStatusText, getStatusClass, checkLogin } = require('../../utils/util');

Page({
  /**
   * 页面的初始数据
   */
  data: {
    // 是否已登录
    isLoggedIn: false,
    // 状态筛选选项
    statusTabs: [
      { label: '全部', value: null },
      { label: '待处理', value: 0 },
      { label: '处理中', value: 1 },
      { label: '待复核', value: 7 },
      { label: '已闭环', value: 5 }
    ],
    // 当前选中的状态
    currentStatus: null,
    // 隐患列表
    list: [],
    // 加载状态
    loading: false,
    // 是否还有更多数据
    hasMore: true,
    // 当前页码
    current: 1,
    // 每页条数
    size: 10
  },

  /**
   * 生命周期函数--监听页面加载
   */
  onLoad() {
    // 立即检查登录状态
    const app = getApp();
    const hasToken = app.globalData.token && app.globalData.userInfo;
    console.log('[list.onLoad] token:', app.globalData.token);
    console.log('[list.onLoad] userInfo:', app.globalData.userInfo);
    console.log('[list.onLoad] hasToken:', hasToken);
    this.setData({ isLoggedIn: hasToken });
  },

  /**
   * 生命周期函数--监听页面显示
   */
  onShow() {
    const app = getApp();
    // 检查登录状态
    const hasToken = app.globalData.token && app.globalData.userInfo;
    console.log('[list.onShow] hasToken:', hasToken);

    if (hasToken) {
      console.log('[list.onShow] 已登录，加载数据');
      this.setData({ isLoggedIn: true });
      // 刷新数据
      this.setData({
        current: 1,
        list: [],
        hasMore: true
      });
      this.loadData();
    } else {
      console.log('[list.onShow] 未登录，弹出登录框');
      this.setData({ isLoggedIn: false });
      // 弹出登录框
      this.showLoginModal();
    }
  },

  /**
   * 显示登录弹窗
   */
  showLoginModal() {
    const app = getApp();
    wx.showModal({
      title: '提示',
      content: '请先登录后再查看隐患列表',
      confirmText: '登录',
      cancelText: '取消',
      success: (res) => {
        if (res.confirm) {
          // 点击登录
          wx.showLoading({ title: '登录中...', mask: true });
          app.login().then(() => {
            wx.hideLoading();
            wx.showToast({ title: '登录成功', icon: 'success' });
            this.setData({
              isLoggedIn: true,
              current: 1,
              list: [],
              hasMore: true
            });
            this.loadData();
          }).catch(err => {
            wx.hideLoading();
            wx.showToast({
              title: typeof err === 'string' ? err : '登录失败',
              icon: 'none'
            });
            // 登录失败，跳回首页
            wx.switchTab({ url: '/pages/index/index' });
          });
        } else {
          // 点击取消，跳回首页
          wx.switchTab({ url: '/pages/index/index' });
        }
      }
    });
  },

  /**
   * 处理登录按钮点击（登录页面的按钮）
   */
  handleLogin() {
    this.showLoginModal();
  },

  /**
   * 检查登录并加载数据
   */
  async checkAndLoad() {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再查看隐患列表' });
    this.setData({ isLoggedIn });
    if (isLoggedIn) {
      this.loadData();
    }
  },

  /**
   * 切换状态筛选
   */
  async changeStatus(e) {
    if (!this.data.isLoggedIn) {
      await this.checkAndLoad();
      return;
    }

    const status = e.currentTarget.dataset.status;
    this.setData({
      currentStatus: status,
      current: 1,
      list: [],
      hasMore: true
    });
    this.loadData();
  },

  /**
   * 加载数据
   */
  async loadData() {
    if (this.data.loading || !this.data.hasMore || !this.data.isLoggedIn) return;

    this.setData({ loading: true });

    try {
      const params = {
        current: this.data.current,
        size: this.data.size
      };

      if (this.data.currentStatus !== null) {
        params.status = this.data.currentStatus;
      }

      const res = await get('/hazard/list', params, false);

      const newList = (res.records || []).map(item => ({
        ...item,
        statusText: getStatusText(item.status),
        statusClass: getStatusClass(item.status),
        createTimeText: formatDate(item.createTime)
      }));

      this.setData({
        list: [...this.data.list, ...newList],
        hasMore: newList.length === this.data.size,
        current: this.data.current + 1,
        loading: false
      });
    } catch (err) {
      console.error('加载数据失败:', err);
      this.setData({ loading: false });
    }
  },

  /**
   * 查看详情
   */
  goDetail(e) {
    const id = e.currentTarget.dataset.id;
    wx.navigateTo({
      url: `/pages/detail/detail?id=${id}`
    });
  },

  /**
   * 下拉刷新
   */
  onPullDownRefresh() {
    this.setData({
      current: 1,
      list: [],
      hasMore: true
    });
    this.loadData().then(() => {
      wx.stopPullDownRefresh();
    });
  },

  /**
   * 上拉加载更多
   */
  onReachBottom() {
    this.loadData();
  }
});
