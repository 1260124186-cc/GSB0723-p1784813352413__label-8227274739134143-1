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
    // 是否停工窗口隐患(需要整改前后对比图)
    isShutdown: false,
    // 整改说明
    rectifyDesc: '',
    // 上传的图片列表(普通整改图)
    images: [],
    // 整改前对比图(停工)
    beforeImages: [],
    // 整改后对比图(停工)
    afterImages: [],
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
      this.setData({
        detail,
        isShutdown: !!detail.shutdownWindowId
      });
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
   * 选择图片(支持分组：images/beforeImages/afterImages)
   */
  chooseImage(e) {
    const field = (e.currentTarget.dataset.field) || 'images';
    const list = this.data[field] || [];
    const count = 9 - list.length;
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

        const startLen = (this.data[field] || []).length;
        this.setData({
          [field]: [...(this.data[field] || []), ...newImages]
        });

        // 上传图片
        newImages.forEach((_item, index) => {
          this.uploadImage(field, startLen + index);
        });
      }
    });
  },

  /**
   * 上传单张图片
   */
  async uploadImage(field, index) {
    const list = this.data[field];

    try {
      const url = await uploadFile('/file/upload', list[index].tempPath);
      list[index].url = url;
      list[index].uploading = false;
      this.setData({ [field]: list });
    } catch (err) {
      console.error('上传失败:', err);
      list[index].uploading = false;
      list[index].error = true;
      this.setData({ [field]: list });
      showError('图片上传失败');
    }
  },

  /**
   * 删除图片
   */
  deleteImage(e) {
    const field = e.currentTarget.dataset.field || 'images';
    const index = e.currentTarget.dataset.index;
    const list = this.data[field];
    list.splice(index, 1);
    this.setData({ [field]: list });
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
    const beforeUploaded = this.data.beforeImages.filter(img => img.url && !img.uploading);
    const afterUploaded = this.data.afterImages.filter(img => img.url && !img.uploading);

    // 停工窗口：至少需要一组对比图或普通整改图
    if (this.data.isShutdown) {
      if (uploadedImages.length === 0 && beforeUploaded.length === 0 && afterUploaded.length === 0) {
        showError('请上传整改照片（可上传整改前后对比图）');
        return;
      }
    } else if (uploadedImages.length === 0) {
      showError('请上传整改后的图片');
      return;
    }

    const confirm = await showConfirm('确定提交整改吗?');
    if (!confirm) return;

    this.setData({ submitting: true });

    try {
      const payload = {
        rectifyDesc: desc,
        imageUrls: uploadedImages.map(img => img.url),
        // 兼容后端旧字段
        images: uploadedImages.map(img => img.url)
      };
      if (this.data.isShutdown) {
        payload.beforeImageUrls = beforeUploaded.map(img => img.url);
        payload.afterImageUrls = afterUploaded.map(img => img.url);
      }
      await post(`/hazard/${this.data.id}/rectify`, payload);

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
