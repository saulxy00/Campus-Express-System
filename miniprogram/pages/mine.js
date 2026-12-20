// 个人中心：把钱包、订单数、消息未读数汇总展示
const store = require('../utils/store');

Page({
  data: {
    user: {},
    avatarText: '同',
    balance: '0.00',
    stats: { published: 0, accepted: 0 },
    unread: 0
  },

  // 用 onShow：从钱包、资料页返回后数字能及时更新
  async onShow() {
    try {
      // 等登录完成，保证拿到的是当前账号的数据
      await store.ready();
      const user = store.getUser();

      // 三份数据互不依赖，并发请求，页面不用一串串等
      const [orders, wallet, unread] = await Promise.all([
        store.getOrders(),
        store.getWallet(),
        store.unreadCount()
      ]);

      this.setData({
        user,
        avatarText: (user.nickname || '同').slice(0, 1),
        balance: wallet.balance.toFixed(2),
        stats: {
          // 订单数按角色算：我发的 / 我接的
          published: orders.filter(o => o.role === 'publisher').length,
          accepted: orders.filter(o => o.role === 'courier').length
        },
        unread
      });
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  goOrders(e) {
    wx.navigateTo({ url: '/pages/my-orders?type=' + e.currentTarget.dataset.type });
  },

  goWallet() {
    wx.navigateTo({ url: '/pages/wallet' });
  },

  goMessages() {
    wx.navigateTo({ url: '/pages/messages' });
  },

  goProfile() {
    wx.navigateTo({ url: '/pages/profile-edit' });
  }
});
