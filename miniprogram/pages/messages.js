// 消息中心：订单状态变化时由后端自动写入消息，这里只负责展示和标记已读
const store = require('../utils/store');

Page({
  data: {
    list: [],
    unread: 0
  },

  async onShow() {
    await this.loadList();
  },

  async loadList() {
    try {
      const list = await store.getMessages();
      // 未读数直接从列表算，省一次请求
      this.setData({
        list,
        unread: list.filter(m => !m.read).length
      });
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  async onTap(e) {
    const id = e.currentTarget.dataset.id;
    const orderNo = e.currentTarget.dataset.no;

    try {
      await store.markRead(id);
    } catch (err) {
      // 标记已读失败不影响看消息，忽略即可
    }
    await this.loadList();

    // 消息里带单号的，点进去看对应订单（订单号就是详情页的 id）
    if (!orderNo) return;
    wx.navigateTo({ url: '/pages/detail?id=' + orderNo });
  }
});
