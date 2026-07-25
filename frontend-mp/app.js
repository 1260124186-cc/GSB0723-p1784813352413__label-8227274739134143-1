/**
 * 小程序入口文件
 * 初始化全局数据和登录逻辑
 */
App({
  // 全局数据
  globalData: {
    // 用户信息
    userInfo: null,
    // 登录Token
    token: '',
    // 后端API地址
    // Docker部署时: http://你的服务器IP:8080/api/wx
    // 本地开发时: http://localhost:8080/api/wx
    baseUrl: 'http://localhost:8080/api/wx',
    // 默认头像
    defaultAvatar: '/images/default-avatar.png'
  },

  /**
   * 小程序启动时执行
   */
  onLaunch() {
    console.log('小程序启动');
    // 从本地存储读取token和userInfo
    const token = wx.getStorageSync('token');
    const userInfo = wx.getStorageSync('userInfo');
    
    if (token && userInfo) {
      this.globalData.token = token;
      this.globalData.userInfo = userInfo;
      // 异步验证token是否有效
      this.getUserInfo();
    } else {
      // token或userInfo缺失，清空所有登录状态
      this.globalData.token = '';
      this.globalData.userInfo = null;
      wx.removeStorageSync('token');
      wx.removeStorageSync('userInfo');
    }
  },

  /**
   * 微信登录
   * @returns {Promise} 返回登录结果
   */
  login() {
    const that = this;
    return new Promise((resolve, reject) => {
      console.log('开始微信登录...');
      console.log('后端地址:', that.globalData.baseUrl);
      
      // 调用微信登录接口获取code
      wx.login({
        success: (res) => {
          console.log('wx.login成功, code:', res.code);
          if (res.code) {
            // 将code发送到后端换取token
            const url = `${that.globalData.baseUrl}/login`;
            console.log('请求后端登录接口:', url);
            
            wx.request({
              url: url,
              method: 'POST',
              header: {
                'Content-Type': 'application/json'
              },
              data: {
                code: res.code
              },
              success: (response) => {
                console.log('后端响应:', response);
                if (response.data && response.data.code === 200) {
                  const { token, user } = response.data.data;
                  // 保存token和用户信息
                  that.globalData.token = token;
                  that.globalData.userInfo = user;
                  wx.setStorageSync('token', token);
                  wx.setStorageSync('userInfo', user);
                  console.log('登录成功, 用户:', user);
                  resolve(user);
                } else {
                  const msg = response.data ? response.data.message : '服务器响应异常';
                  console.error('登录失败:', msg);
                  reject(msg || '登录失败');
                }
              },
              fail: (err) => {
                console.error('登录请求失败:', err);
                reject('网络错误,请检查后端服务是否启动');
              }
            });
          } else {
            console.error('获取code失败');
            reject('获取登录code失败');
          }
        },
        fail: (err) => {
          console.error('wx.login失败:', err);
          reject('微信登录失败');
        }
      });
    });
  },

  /**
   * 获取用户信息
   */
  getUserInfo() {
    wx.request({
      url: `${this.globalData.baseUrl}/user/info`,
      method: 'GET',
      header: {
        'Authorization': `Bearer ${this.globalData.token}`
      },
      success: (res) => {
        if (res.data.code === 200) {
          this.globalData.userInfo = res.data.data;
          wx.setStorageSync('userInfo', res.data.data);
        } else if (res.data.code === 20001 || res.data.code === 20002 || res.data.code === 20003) {
          // Token过期，清空登录状态
          console.log('Token已过期，清空登录状态');
          this.globalData.token = '';
          this.globalData.userInfo = null;
          wx.removeStorageSync('token');
          wx.removeStorageSync('userInfo');
        }
      },
      fail: () => {
        // 请求失败，不清空token，可能是网络问题
        console.log('获取用户信息失败');
      }
    });
  },

  /**
   * 检查是否已登录,未登录则自动登录
   * @returns {Promise}
   */
  checkLogin() {
    if (this.globalData.token) {
      return Promise.resolve(this.globalData.userInfo);
    }
    return this.login();
  }
});
