const { get, post, uploadFile, resetUploadQueue } = require('../../utils/request');
const { showSuccess, showError, showConfirm, checkLogin, parseErrorMessage, showErrorWithRetry } = require('../../utils/util');

Page({
  data: {
    id: null,
    detail: null,
    rectifyDesc: '',
    images: [],
    beforeImages: [],
    submitting: false,
    isShutdown: false
  },

  async onLoad(options) {
    const isLoggedIn = await checkLogin({ tip: '请先登录后再提交整改' });
    if (!isLoggedIn) { wx.navigateBack(); return; }
    this.setData({ id: options.id });
    this.loadDetail();
  },

  onUnload() {
    resetUploadQueue();
  },

  async loadDetail() {
    try {
      const detail = await get(`/hazard/detail/${this.data.id}`);
      const isShutdown = detail.recordType >= 1;
      let deadlineText = '';
      if (detail.deadline) {
        const d = new Date(detail.deadline.replace(/-/g, '/').replace('T', ' '));
        const pad = n => String(n).padStart(2, '0');
        deadlineText = `${pad(d.getMonth()+1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
      }
      this.setData({
        detail: { ...detail, deadlineText },
        isShutdown
      });
    } catch (err) {
      showError(parseErrorMessage(err));
    }
  },

  inputDesc(e) {
    this.setData({ rectifyDesc: e.detail.value });
  },

  chooseImage() {
    this.doChooseImage('images');
  },

  chooseBeforeImage() {
    this.doChooseImage('beforeImages');
  },

  doChooseImage(field) {
    const list = this.data[field];
    const count = 9 - list.length;
    if (count <= 0) { showError('最多上传9张图片'); return; }

    wx.chooseMedia({
      count, mediaType: ['image'], sourceType: ['album', 'camera'], camera: 'back',
      success: (res) => {
        const startIdx = list.length;
        const newImages = res.tempFiles.map((file, idx) => ({
          tempPath: file.tempFilePath, url: '', uploading: true, _idx: startIdx + idx
        }));
        this.setData({ [field]: [...list, ...newImages] });
        newImages.forEach((img) => {
          this.uploadImage(field, img._idx);
        });
      }
    });
  },

  async uploadImage(field, index) {
    const list = this.data[field];
    const img = list[index];
    try {
      const url = await uploadFile('/file/upload', img.tempPath);
      list[index].url = url;
      list[index].uploading = false;
      this.setData({ [field]: list });
    } catch (err) {
      list[index].uploading = false;
      list[index].error = true;
      this.setData({ [field]: list });
      showError('图片上传失败');
    }
  },

  deleteImage(e) {
    const index = e.currentTarget.dataset.index;
    const images = this.data.images;
    images.splice(index, 1);
    this.setData({ images });
  },

  deleteBeforeImage(e) {
    const index = e.currentTarget.dataset.index;
    const beforeImages = this.data.beforeImages;
    beforeImages.splice(index, 1);
    this.setData({ beforeImages });
  },

  async submit() {
    const desc = this.data.rectifyDesc.trim();
    if (!desc) { showError('请填写整改说明'); return; }
    if (desc.length < 10) { showError('整改说明至少10个字符'); return; }
    if (desc.length > 500) { showError('整改说明不能超过500个字符'); return; }

    const uploadedImages = this.data.images.filter(img => img.url && !img.uploading);
    if (uploadedImages.length === 0) { showError('请上传整改后的图片'); return; }

    const uploadedBeforeImages = this.data.beforeImages.filter(img => img.url && !img.uploading);

    const confirm = await showConfirm('确定提交整改吗?');
    if (!confirm) return;

    this.setData({ submitting: true });

    try {
      const submitData = {
        rectifyDesc: desc,
        imageUrls: uploadedImages.map(img => img.url)
      };

      if (this.data.isShutdown && uploadedBeforeImages.length > 0) {
        submitData.beforeImageUrls = uploadedBeforeImages.map(img => img.url);
        submitData.afterImageUrls = uploadedImages.map(img => img.url);
      }

      await post(`/hazard/${this.data.id}/rectify`, submitData);

      showSuccess('提交成功');
      setTimeout(() => wx.navigateBack(), 1500);
    } catch (err) {
      const errMsg = parseErrorMessage(err);
      await showErrorWithRetry(errMsg, () => this.submit(), { title: '提交失败', retryText: '重试', cancelText: '取消' });
    } finally {
      this.setData({ submitting: false });
    }
  }
});
