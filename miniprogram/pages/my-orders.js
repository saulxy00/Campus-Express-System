// 我的订单：两个 Tab 走同一个接口，只是参数不同（我发布的 / 我接取的）
const store = require('../utils/store');
const STATUS_TEXT = store.STATUS_TEXT;

Page({
  data: {
    type: 'published',   // published 我发布的 / accepted 我接取的
    list: [],
    refreshing: false
  },

  onLoad(query) {
    if (query && query.type) this.setData({ type: query.type });
  },

  async onShow() {
    await this.loadList();
  },

  // 下拉刷新：重新请求一遍订单状态
  async onRefresh() {
    this.setData({ refreshing: true });
    await this.loadList();
    this.setData({ refreshing: false });
  },

  onPullDownRefresh() {
    this.onRefresh().then(() => wx.stopPullDownRefresh());
  },

  onSwitch(e) {
    const type = e.currentTarget.dataset.type;
    this.setData({ type }, () => this.loadList());
  },

  async loadList() {
    try {
      // 后端一个接口两种视角：role=publisher 我发布的，role=courier 我接的
      // 返回结果本来就只含"我的"，不会混进别人还没接的单
      const list = await store.getMyOrders(this.data.type);

      this.setData({
        list: list.map(o => Object.assign({}, o, {
          statusText: STATUS_TEXT[o.status] || o.statusText
        }))
      });
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
      this.setData({ refreshing: false });
    }
  },

  goDetail(e) {
    wx.navigateTo({ url: '/pages/detail?id=' + e.currentTarget.dataset.id });
  }
});
