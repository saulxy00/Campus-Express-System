// 订单详情：根据"我是谁 + 当前状态"决定显示哪些按钮
// 所有操作都调后端接口，接口内部会校验状态和权限，前端只负责把结果刷新出来
const store = require('../utils/store');

Page({
  data: {
    order: null,
    role: '',        // publisher 我发布的 / courier 我接的 / visitor 还没接
    steps: [],
    contactName: '',
    contactPhone: '',
    hasAction: false
  },

  onLoad(query) {
    // 传进来的 id 就是订单号（如 KD20261216105645606），是字符串，直接用
    this.orderId = query.id;
  },

  // 用 onShow：操作完状态变了、从评价页返回，都要重新查一次详情
  async onShow() {
    await this.loadOrder();
  },

  async loadOrder() {
    let order = null;

    try {
      order = await store.getOrder(this.orderId);
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
      return;
    }

    if (!order) {
      wx.showToast({ title: '订单不存在', icon: 'none' });
      setTimeout(() => wx.navigateBack(), 600);
      return;
    }

    // 谁在看这单：数据层已经按 publisherId / courierId 算好了
    const role = order.role;

    // 接单后才给看取件码（自己发的单一直能看）
    const canSeeCode = role === 'publisher' || order.status !== 'pending';

    // 时间线：五个节点，有时间的才算走过
    const steps = [
      { name: '发布', time: order.createTime, done: true },
      { name: '接单', time: order.acceptTime, done: !!order.acceptTime },
      { name: '出库', time: order.pickedAt, done: !!order.pickedAt },
      { name: '送达', time: order.deliverTime, done: !!order.deliverTime },
      { name: '完成', time: order.finishTime, done: order.status === 'finished' }
    ];

    // 对方联系方式：后端只在出库之后才返回手机号，没返回就显示空
    let contactName = '';
    let contactPhone = '';
    if (role === 'publisher' && order.courierName) {
      contactName = order.courierName;
      contactPhone = order.courierPhone;
    } else if (role === 'courier') {
      contactName = order.publisherName || '发布者';
      contactPhone = order.publisherPhone;
    }

    const review = order.review;
    const starText = review
      ? '★★★★★'.slice(0, review.stars) + '☆☆☆☆☆'.slice(0, 5 - review.stars)
      : '';

    // 有没有可点的按钮：wxml 里据此决定要不要显示底部操作栏
    const hasAction =
      (role === 'visitor' && order.status === 'pending') ||
      (role === 'courier' && (order.status === 'taken' || order.status === 'picked')) ||
      (role === 'publisher' && ['pending', 'taken', 'picked', 'done'].indexOf(order.status) >= 0) ||
      (role === 'publisher' && order.status === 'finished' && !order.review);

    this.setData({
      order: Object.assign({}, order, {
        statusText: store.STATUS_TEXT[order.status] || order.statusText,
        codeText: canSeeCode ? order.code : '接单后可见',
        review: review ? Object.assign({}, review, { starText }) : null
      }),
      role,
      steps,
      contactName,
      contactPhone,
      hasAction
    });
  },

  // 统一处理"调接口 → 提示 → 刷新"，避免每个按钮重复写 try/catch
  async submit(fn, okText) {
    wx.showLoading({ title: '处理中', mask: true });
    try {
      await fn();
      wx.hideLoading();
      wx.showToast({ title: okText, icon: 'success' });
      await this.loadOrder();
    } catch (err) {
      wx.hideLoading();
      // 后端的业务提示（余额不足、状态不对、不能接自己的单……）直接弹出来
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  // ===== 代取员操作 =====

  // 接单
  onAccept() {
    wx.showModal({
      title: '确认接单',
      content: '接单后请按时出库并送达，确认接取吗？',
      confirmText: '确认接单',
      confirmColor: '#2fb344',
      success: (res) => {
        if (!res.confirm) return;
        this.submit(() => store.acceptOrder(this.orderId), '接单成功');
      }
    });
  },

  // 出库：从这一刻开始双方能看到对方手机号（后端按 pickedAt 判断）
  onPickup() {
    wx.showModal({
      title: '确认出库',
      content: '已经取到快递了吗？确认后订单进入配送中。',
      confirmText: '已取到',
      confirmColor: '#2fb344',
      success: (res) => {
        if (!res.confirm) return;
        this.submit(() => store.pickupOrder(this.orderId), '已出库');
      }
    });
  },

  // 送达：必须选一张送达照片（先上传换路径，再提交送达）
  onDeliver() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      success: (res) => {
        const photo = res.tempFiles[0].tempFilePath;
        this.submit(() => store.deliverOrder(this.orderId, photo), '已确认送达');
      }
    });
  },

  // ===== 发布者操作 =====

  onConfirm() {
    wx.showModal({
      title: '确认收货',
      content: '确认收到快递？确认后代取费将结算给代取员。',
      confirmText: '确认收货',
      confirmColor: '#2fb344',
      success: (res) => {
        if (!res.confirm) return;
        this.submit(() => store.confirmOrder(this.orderId), '已完成');
      }
    });
  },

  onCancel() {
    wx.showModal({
      title: '取消订单',
      content: '取消后订单从大厅移除，托管的代取费原路退回，确定吗？',
      confirmText: '取消订单',
      confirmColor: '#e64340',
      success: (res) => {
        if (!res.confirm) return;
        this.submit(() => store.cancelOrder(this.orderId), '已取消');
      }
    });
  },

  goReview() {
    wx.navigateTo({ url: '/pages/review?id=' + this.orderId });
  },

  // 呼叫对方：号码里的横线去掉才能拨
  onCall() {
    const phone = (this.data.contactPhone || '').replace(/[^\d]/g, '');
    if (!phone) return wx.showToast({ title: '暂无联系方式', icon: 'none' });

    wx.makePhoneCall({ phoneNumber: phone });
  },

  // 图片地址在数据层已经拼成完整地址了，这里直接预览
  onPreview(e) {
    wx.previewImage({ urls: [e.currentTarget.dataset.src] });
  }
});
