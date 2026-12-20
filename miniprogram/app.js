// app.js
const store = require('./utils/store');

App({
  onLaunch() {
    // 本地已有 token 就直接复用，只有第一次（或 token 失效）才真正登录。
    // 否则每重新编译一次小程序都会新登录一次，t_token 表会越来越长。
    store.ready().catch((err) => {
      console.warn('启动登录失败：' + err.message);
    });
  },

  globalData: {
    // 预留的全局字段，页面统一从 utils/store 里取用户信息
    userInfo: null
  }
});
