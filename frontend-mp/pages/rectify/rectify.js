/**
 * 提交整改页面
 * 停工窗口隐患支持上传整改前/整改后对比照片; 普通隐患保持原行为
 */
const { get, post, uploadFile, resetUploadQueue } = require('../../utils/request');
const { showSuccess, showError, showConfirm, checkLogin, parseErrorMessage, showErrorWithRetry } = require('../../utils/util');

Page({
  data: {
    id: null,
    detail: null,
    /** 是否停工窗口隐患 */
    isShutdown: false,
    /** 是否高风险(停工高风险整改后进入待复核) */
    isHighRisk: false,
    rectifyDesc: '',
    // 普通隐患: 整改后图片(兼容旧字段)
    images: [],
    // 停工窗口: 整改前/后对比图
    beforeImages: [],
    afterImages: [],
    submitting: false
  },

  async onLoad(options) {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再提交整改' });
    if (!isLoggedIn) {
      wx.navigateBack();
      return;
    }
    this.setData({ id: options.id });
    this.loadDetail();
  },

  onUnload() {
    resetUploadQueue();
  },

  async loadDetail() {
    try {
      const detail = await get(`/hazard/detail/${this.data.id}`);
      const isShutdown = detail.shutdownFlag === 1;
      const isHighRisk = isShutdown && detail.highRisk === 1;
      this.setData({ detail, isShutdown, isHighRisk });
    } catch (err) {
      console.error('加载详情失败:', err);
      showError(parseErrorMessage(err));
    }
  },

  inputDesc(e) {
    this.setData({ rectifyDesc: e.detail.value });
  },

  // ========== 普通隐患图片 ==========
  chooseImage() {
    const count = 9 - this.data.images.length;
    if (count <= 0) { showError('最多上传9张图片'); return; }
    wx.chooseMedia({
      count,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      camera: 'back',
      success: (res) => {
        const newImages = res.tempFiles.map(file => ({
          tempPath: file.tempFilePath, url: '', uploading: true
        }));
        this.setData({ images: [...this.data.images, ...newImages] });
        newImages.forEach((_, index) => {
          this.uploadImage(this.data.images.length - newImages.length + index, 'images');
        });
      }
    });
  },

  // ========== 停工窗口: 整改前 / 整改后 ==========
  chooseBeforeImage() {
    this.chooseShutdownImage('before');
  },
  chooseAfterImage() {
    this.chooseShutdownImage('after');
  },
  chooseShutdownImage(kind) {
    const key = kind === 'before' ? 'beforeImages' : 'afterImages';
    const current = this.data[key];
    const count = 9 - current.length;
    if (count <= 0) { showError('最多上传9张图片'); return; }
    wx.chooseMedia({
      count,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      camera: 'back',
      success: (res) => {
        const newImages = res.tempFiles.map(file => ({
          tempPath: file.tempFilePath, url: '', uploading: true
        }));
        this.setData({ [key]: [...current, ...newImages] });
        newImages.forEach((_, index) => {
          this.uploadShutdownImage(current.length + index, key);
        });
      }
    });
  },

  async uploadImage(index) {
    const images = this.data.images;
    const img = images[index];
    try {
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

  async uploadShutdownImage(index, key) {
    const list = this.data[key];
    const img = list[index];
    try {
      const url = await uploadFile('/file/upload', img.tempPath);
      list[index].url = url;
      list[index].uploading = false;
      this.setData({ [key]: list });
    } catch (err) {
      console.error('上传失败:', err);
      list[index].uploading = false;
      list[index].error = true;
      this.setData({ [key]: list });
      showError('图片上传失败');
    }
  },

  deleteImage(e) {
    const { index } = e.currentTarget.dataset;
    const images = this.data.images;
    images.splice(index, 1);
    this.setData({ images });
  },
  deleteBeforeImage(e) { this.deleteShutdownImage(e, 'beforeImages'); },
  deleteAfterImage(e) { this.deleteShutdownImage(e, 'afterImages'); },
  deleteShutdownImage(e, key) {
    const { index } = e.currentTarget.dataset;
    const list = this.data[key];
    list.splice(index, 1);
    this.setData({ [key]: list });
  },

  async submit() {
    const desc = this.data.rectifyDesc.trim();
    if (!desc) { showError('请填写整改说明'); return; }
    if (desc.length < 10) { showError('整改说明至少10个字符'); return; }
    if (desc.length > 500) { showError('整改说明不能超过500个字符'); return; }

    let payload;
    if (this.data.isShutdown) {
      const before = this.data.beforeImages.filter(i => i.url && !i.uploading).map(i => i.url);
      const after = this.data.afterImages.filter(i => i.url && !i.uploading).map(i => i.url);
      if (after.length === 0) { showError('请上传整改后照片'); return; }
      payload = { rectifyDesc: desc, beforeImageUrls: before, afterImageUrls: after };
    } else {
      const uploaded = this.data.images.filter(i => i.url && !i.uploading);
      if (uploaded.length === 0) { showError('请上传整改后的图片'); return; }
      payload = { rectifyDesc: desc, imageUrls: uploaded.map(i => i.url) };
    }

    const confirm = await showConfirm(this.data.isHighRisk
      ? '确定提交整改吗? 高风险隐患整改后将进入复核环节。'
      : '确定提交整改吗?');
    if (!confirm) return;

    this.setData({ submitting: true });
    try {
      await post(`/hazard/${this.data.id}/rectify`, payload);
      showSuccess('提交成功');
      setTimeout(() => wx.navigateBack(), 1500);
    } catch (err) {
      console.error('提交失败:', err);
      const errMsg = parseErrorMessage(err);
      await showErrorWithRetry(errMsg, () => this.submit(), { title: '提交失败', retryText: '重试', cancelText: '取消' });
    } finally {
      this.setData({ submitting: false });
    }
  }
});
