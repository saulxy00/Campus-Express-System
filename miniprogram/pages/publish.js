// 发单：重量决定代取费（规则和后端一致），购买凭证必须上传
// 提交时先把凭证图上传到后端，拿到路径再下单，接口地址和后端发布接口对应
const store = require('../utils/store');

Page({
  data: {
    form: {
      receiver: '',
      from: '',
      code: '',
      to: '',
      weight: '',
      value: '',
      note: '',
      proof: ''
    },
    price: 0
  },

  // 所有输入框共用一个方法，靠 data-key 区分写回哪个字段
  onInput(e) {
    const key = e.currentTarget.dataset.key;
    this.setData({ ['form.' + key]: e.detail.value });

    // 重量一变就重算代取费，用户不用自己算（最终价格以后端算的为准）
    if (key === 'weight') {
      this.setData({ price: store.computePrice(e.detail.value) });
    }
  },

  // 凭证：从相册或相机选一张，先拿到本地临时路径，提交时才真正上传
  onChooseProof() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      success: (res) => {
        this.setData({ 'form.proof': res.tempFiles[0].tempFilePath });
      }
    });
  },

  onRemoveProof() {
    this.setData({ 'form.proof': '' });
  },

  async onSubmit() {
    const f = this.data.form;
    const weight = Number(f.weight);
    const value = Number(f.value);

    // 校验顺序和表单顺序一致，提示更好找（也和后端的校验规则保持一致）
    if (!f.receiver.trim()) return this.toast('请填写收件人');
    if (!f.from.trim()) return this.toast('请填写取件地点');
    if (!f.code.trim()) return this.toast('请填写取件码');
    if (!f.to.trim()) return this.toast('请填写送达地点');
    if (!weight || weight > 50) return this.toast('重量需在 0.1 - 50kg 之间');
    if (!value || value < 0.01 || value > 200) return this.toast('物品价值需在 0.01 - 200 元之间');
    if (!f.proof) return this.toast('请上传购买凭证');

    wx.showLoading({ title: '发布中', mask: true });

    try {
      await store.publishOrder({
        receiver: f.receiver.trim(),
        from: f.from.trim(),
        to: f.to.trim(),
        code: f.code.trim(),
        weight,
        value,
        note: f.note.trim(),
        proof: f.proof
      });

      wx.hideLoading();
      wx.showToast({ title: '发布成功', icon: 'success' });

      // 清空表单，避免下次发单带着上一条的数据
      this.setData({
        form: { receiver: '', from: '', code: '', to: '', weight: '', value: '', note: '', proof: '' },
        price: 0
      });

      // 等一下再回大厅，让 toast 能被看到（大厅 onShow 会重新拉接口，新单立刻出现）
      setTimeout(() => wx.switchTab({ url: '/pages/index/index' }), 700);
    } catch (err) {
      wx.hideLoading();
      // 后端会挡住"未实名""没填手机号""余额不足"等情况，直接把它的话弹出来
      this.toast(err.message);
    }
  },

  toast(title) {
    wx.showToast({ title, icon: 'none' });
  }
});
