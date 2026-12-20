// 大厅：显示我看到的全部订单（自己发的带"我的"标签），别人待接的单可以直接接
// 数据全部来自后端接口，每次 onShow / 下拉刷新都重新拉一遍，保证状态是新的
const store = require('../../utils/store');
const STATUS_TEXT = store.STATUS_TEXT;

Page({
  data: {
    currentStatus: 'all',
    statusTabs: [
      { label: '全部', value: 'all' },
      { label: '待接单', value: 'pending' },
      { label: '进行中', value: 'ongoing' },
      { label: '已完成', value: 'finished' }
    ],
    allList: [],
    showList: [],
    refreshing: false
  },

  // 每次显示都重新请求接口：发单页发布后、详情页改了状态，回来都能看到最新结果
  async onShow() {
    await this.loadOrders();
  },

  async loadOrders() {
    try {
      // 大厅 + 我发布的 + 我接取的，合并成一份（接口内部已按订单号去重）
      const allList = await store.getOrders();
      this.setData({ allList }, () => this.filterList(this.data.currentStatus));
    } catch (err) {
      // 常见原因：后端没启动、手机和电脑不在同一个 WiFi，直接把后端的错误文案弹出来
      wx.showToast({ title: err.message, icon: 'none' });
      this.setData({ refreshing: false });
    }
  },

  // 下拉刷新：重新请求一遍，刚被接走 / 刚取消的单会立刻从列表里消失
  async onRefresh() {
    this.setData({ refreshing: true });
    await this.loadOrders();
    this.setData({ refreshing: false });
  },

  onPullDownRefresh() {
    this.onRefresh().then(() => wx.stopPullDownRefresh());
  },

  onStatusChange(e) {
    this.filterList(e.currentTarget.dataset.value);
  },

  filterList(status) {
    const all = this.data.allList;
    // 已取消的单不再出现在大厅（"我的订单"里还能看到）
    let list = all.filter(o => o.status !== 'canceled');

    if (status === 'pending') {
      list = all.filter(o => o.status === 'pending');
    } else if (status === 'ongoing') {
      // 已接单 / 配送中 / 已送达 都算进行中
      list = all.filter(o => ['taken', 'picked', 'done'].indexOf(o.status) >= 0);
    } else if (status === 'finished') {
      list = all.filter(o => o.status === 'finished');
    }

    // 顺手把展示用文案算好，wxml 里就不用写逻辑
    list = list.map(o => Object.assign({}, o, {
      statusText: STATUS_TEXT[o.status] || o.statusText,
      // 别人的单还没接时，取件码不给看（后端对路人也不返回取件码）
      codeText: (o.source === 'published' || o.status !== 'pending') ? o.code : '接单后可见'
    }));

    this.setData({ currentStatus: status, showList: list });
  },

  goDetail(e) {
    // 这里的 id 就是订单号，详情页拿它去查接口
    wx.navigateTo({ url: '/pages/detail?id=' + e.currentTarget.dataset.id });
  },

  // 接单：调后端抢单接口，"我接取的"、消息、详情页都会同步变化
  onTake(e) {
    const id = e.currentTarget.dataset.id;

    wx.showModal({
      title: '确认接单',
      content: '接单后请按时出库并送达，确认接取这个订单吗？',
      confirmText: '确认接单',
      confirmColor: '#2fb344',
      success: async (res) => {
        if (!res.confirm) return;

        try {
          await store.acceptOrder(id);
          wx.showToast({ title: '接单成功', icon: 'success' });
          await this.loadOrders();
        } catch (err) {
          // 后端会挡住"自己接自己的单""手慢了被别人接走"等情况
          wx.showToast({ title: err.message, icon: 'none' });
        }
      }
    });
  }
});
