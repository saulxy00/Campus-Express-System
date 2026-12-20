// 评价：给已完成的订单打分，一单只能评一次（后端用唯一索引兜底）
const store = require('../utils/store');

Page({
  data: {
    stars: 5,
    starList: [1, 2, 3, 4, 5],
    content: '',
    reviewed: null    // 已经评过就把内容读出来，只读展示
  },

  onLoad(query) {
    // id 就是订单号
    this.orderId = query.id;
  },

  async onShow() {
    try {
      const order = await store.getOrder(this.orderId);
      if (order && order.review) {
        this.setData({ reviewed: order.review });
      }
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  onStar(e) {
    if (this.data.reviewed) return;
    this.setData({ stars: Number(e.currentTarget.dataset.star) });
  },

  onInput(e) {
    this.setData({ content: e.detail.value });
  },

  async onSubmit() {
    if (this.data.reviewed) return;

    wx.showLoading({ title: '提交中', mask: true });

    try {
      // 后端按订单关系判断"我是发布者还是代取员"，同时挡住重复评价
      await store.saveReview(this.orderId, {
        stars: this.data.stars,
        content: this.data.content.trim()
      });

      wx.hideLoading();
      wx.showToast({ title: '评价成功', icon: 'success' });
      setTimeout(() => wx.navigateBack(), 700);
    } catch (err) {
      wx.hideLoading();
      wx.showToast({ title: err.message, icon: 'none' });
    }
  }
});
