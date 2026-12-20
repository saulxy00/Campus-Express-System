// 钱包：余额、充值/提现（演示用）、收支流水，数据都来自后端 /api/wallet
const store = require('../utils/store');

Page({
  data: {
    balance: '0.00',
    records: []
  },

  async onShow() {
    await this.loadWallet();
  },

  async loadWallet() {
    try {
      const wallet = await store.getWallet();

      // 金额带符号显示：正数补 +，负数本身带 -
      const records = wallet.records.map(r => Object.assign({}, r, {
        amountText: (r.amount > 0 ? '+' : '') + r.amount.toFixed(2),
        income: r.amount > 0
      }));

      this.setData({
        balance: wallet.balance.toFixed(2),
        records
      });
    } catch (err) {
      wx.showToast({ title: err.message, icon: 'none' });
    }
  },

  onRecharge() {
    this.inputAmount('充值', 'recharge');
  },

  onWithdraw() {
    this.inputAmount('提现', 'withdraw');
  },

  // 用带输入框的模态框收金额，省掉一个新页面
  inputAmount(title, type) {
    wx.showModal({
      title: title + '金额',
      editable: true,
      placeholderText: '请输入金额（元）',
      success: async (res) => {
        if (!res.confirm) return;

        const amount = Number(res.content);
        if (!amount || amount <= 0) return this.toast('请输入正确的金额');

        wx.showLoading({ title: '处理中', mask: true });
        try {
          // 充值和提现都是后端接口：金额上下限、余额够不够都由后端判断
          if (type === 'recharge') {
            await store.recharge(amount);
          } else {
            await store.withdraw(amount);
          }
          wx.hideLoading();
          await this.loadWallet();
          wx.showToast({ title: title + '成功', icon: 'success' });
        } catch (err) {
          wx.hideLoading();
          this.toast(err.message);
        }
      }
    });
  },

  toast(title) {
    wx.showToast({ title, icon: 'none' });
  }
});
