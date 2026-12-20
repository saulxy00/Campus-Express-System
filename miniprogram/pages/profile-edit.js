// 编辑资料：昵称、学号、姓名、手机号
// 保存时：昵称/手机号走 PUT /api/me，姓名 + 学号走实名接口
const store = require('../utils/store');

Page({
  data: {
    form: {
      nickname: '',
      studentNo: '',
      realName: '',
      phone: ''
    },
    verified: false
  },

  async onLoad() {
    // 先还原后端的最新资料，再填到表单里
    try {
      await store.ready();
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }

    const user = store.getUser();
    this.setData({
      form: {
        nickname: user.nickname || '',
        studentNo: user.studentNo || '',
        realName: user.realName || '',
        phone: user.phone || ''
      },
      verified: !!user.verified
    });
  },

  onInput(e) {
    const key = e.currentTarget.dataset.key;
    this.setData({ ['form.' + key]: e.detail.value });
  },

  async onSave() {
    const f = this.data.form;

    if (!f.nickname.trim()) return this.toast('请填写昵称');
    if (f.nickname.trim().length > 10) return this.toast('昵称不能超过 10 个字');
    if (!/^\d{8,12}$/.test(f.studentNo.trim())) return this.toast('学号应为 8-12 位数字');
    if (f.phone && !/^1\d{10}$/.test(f.phone.trim())) return this.toast('手机号格式不正确');

    wx.showLoading({ title: '保存中', mask: true });

    try {
      const user = await store.saveUser({
        nickname: f.nickname.trim(),
        studentNo: f.studentNo.trim(),
        realName: f.realName.trim(),
        phone: f.phone.trim()
      });

      wx.hideLoading();
      this.setData({ verified: !!user.verified });
      wx.showToast({ title: '已保存', icon: 'success' });
      setTimeout(() => wx.navigateBack(), 600);
    } catch (err) {
      wx.hideLoading();
      // 例如学号已被别的账号实名过，后端会给出具体原因
      this.toast(err.message);
    }
  },

  toast(title) {
    wx.showToast({ title, icon: 'none' });
  }
});
