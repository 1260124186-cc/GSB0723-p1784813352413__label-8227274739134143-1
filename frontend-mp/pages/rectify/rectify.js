/**
 * 提交整改页面
 */
const { get, post, uploadFile, resetUploadQueue } = require('../../utils/request');
const { showSuccess, showError, showConfirm, checkLogin, parseErrorMessage, showErrorWithRetry } = require('../../utils/util');

Page({
  /**
   * 页面的初始数据
   */
  data: {
    // 隐患ID
    id: null,
    // 隐患详情
    detail: null,
    // 整改说明
    rectifyDesc: '',
    // 上传的图片列表
    images: [],
    // 提交中
    submitting: false
  },

  /**
   * 生命周期函数--监听页面加载
   */
  async onLoad(options) {
    // 检查登录状态
    const isLoggedIn = await checkLogin({ tip: '请先登录后再提交整改' });
    if (!isLoggedIn) {
      wx.navigateBack();
      return;
    }
    
    this.setData({ id: options.id });
    this.loadDetail();
  },

  /**
   * 生命周期函数--监听页面卸载
   */
  onUnload() {
    // 页面卸载时重置上传队列
    resetUploadQueue();
  },

  /**
   * 加载隐患详情
   */
  async loadDetail() {
    try {
      const detail = await get(`/hazard/detail/${this.data.id}`);
      this.setData({ detail });
    } catch (err) {
      console.error('加载详情失败:', err);
      const errMsg = parseErrorMessage(err);
      showError(errMsg);
    }
  },

  /**
   * 输入整改说明
   */
  inputDesc(e) {
    this.setData({
      rectifyDesc: e.detail.value
    });
  },

  /**
   * 选择图片
   */
  chooseImage() {
    const count = 9 - this.data.images.length;
    if (count <= 0) {
      showError('最多上传9张图片');
      return;
    }

    wx.chooseMedia({
      count: count,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      camera: 'back',
      success: (res) => {
        const newImages = res.tempFiles.map(file => ({
          tempPath: file.tempFilePath,
          url: '',
          uploading: true
        }));

        this.setData({
          images: [...this.data.images, ...newImages]
        });

        // 上传图片
        newImages.forEach((img, index) => {
          this.uploadImage(this.data.images.length - newImages.length + index);
        });
      }
    });
  },

  /**
   * 上传单张图片
   */
  async uploadImage(index) {
    const images = this.data.images;
    const img = images[index];

    try {
      // 修复：uploadFile 需要传入 URL 和 filePath 两个参数
      const url = await uploadFile('/file/upload', img.tempPath);
      images[index].url = url;
      images[index].uploading = false;
      this.setData({ images });
    } catch (err) {
      console.error('上传失败:', err);
      images[index].uploading = false;
      images[index].error = true;
      this.setData({ images });
      showError('图片上传失败');
    }
  },

  /**
   * 删除图片
   */
  deleteImage(e) {
    const index = e.currentTarget.dataset.index;
    const images = this.data.images;
    images.splice(index, 1);
    this.setData({ images });
  },

  /**
   * 提交整改
   */
  async submit() {
    // 验证整改说明长度
    const desc = this.data.rectifyDesc.trim();
    if (!desc) {
      showError('请填写整改说明');
      return;
    }
    
    if (desc.length < 10) {
      showError('整改说明至少10个字符');
      return;
    }
    
    if (desc.length > 500) {
      showError('整改说明不能超过500个字符');
      return;
    }

    const uploadedImages = this.data.images.filter(img => img.url && !img.uploading);
    if (uploadedImages.length === 0) {
      showError('请上传整改后的图片');
      return;
    }

    const confirm = await showConfirm('确定提交整改吗?');
    if (!confirm) return;

    this.setData({ submitting: true });

    try {
      // 修复：接口路径应该是 /hazard/{id}/rectify
      await post(`/hazard/${this.data.id}/rectify`, {
        rectifyDesc: desc,
        images: uploadedImages.map(img => img.url)
      });

      showSuccess('提交成功');

      setTimeout(() => {
        wx.navigateBack();
      }, 1500);
    } catch (err) {
      console.error('提交失败:', err);
      
      // 使用增强的错误处理
      const errMsg = parseErrorMessage(err);
      
      // 提供重试选项
      await showErrorWithRetry(errMsg, () => this.submit(), {
        title: '提交失败',
        retryText: '重试',
        cancelText: '取消'
      });
    } finally {
      this.setData({ submitting: false });
    }
  }
});
