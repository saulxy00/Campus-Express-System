// 后端接口的统一入口：页面不直接写 wx.request，换地址 / 加请求头 / 统一报错都只改这一个文件
//
// BASE_URL 说明：
//   1) 微信开发者工具（模拟器）里跑：localhost 和局域网 IP 都行（都在同一台电脑上）
//   2) 真机预览：手机访问不到电脑的 localhost，必须用电脑的局域网 IP
//   3) 当前用的是本机 WLAN 地址 172.26.104.228，模拟器和真机都能连；
//      换了网络（IP 变了）就用 ipconfig 查新的 IPv4 再改这里
const BASE_URL = 'http://172.26.104.228:8080';

// token 存在本地 storage：登录一次就够了，之后每个请求自动带上
const TOKEN_KEY = 'token';

function getToken() {
  return wx.getStorageSync(TOKEN_KEY) || '';
}

function setToken(token) {
  wx.setStorageSync(TOKEN_KEY, token);
}

function clearToken() {
  wx.removeStorageSync(TOKEN_KEY);
}

// 请求头：有 token 就带 Authorization，后端拦截器靠它认人
function buildHeader(extra) {
  const header = Object.assign({ 'Content-Type': 'application/json' }, extra || {});
  const token = getToken();
  if (token) header.Authorization = 'Bearer ' + token;
  return header;
}

// 后端所有接口都是 { code, msg, data }：code === 0 才是成功
// 这里统一判断，页面里就只写 try/catch，不用每次自己判 code
function unwrap(res, resolve, reject) {
  const body = res.data || {};

  // 401 = token 过期或被删（退出登录），标记一下，让数据层自动重新登录
  if (res.statusCode === 401) {
    clearToken();
    const err = new Error(body.msg || '登录已失效');
    err.unauthorized = true;
    reject(err);
    return;
  }

  if (res.statusCode !== 200 || body.code !== 0) {
    // msg 是后端写好的中文提示（如"余额不足""手慢了，这单已经被接走"），直接给页面用
    reject(new Error(body.msg || '请求失败（' + res.statusCode + '）'));
    return;
  }

  resolve(body.data);
}

function request(url, method, data) {
  return new Promise((resolve, reject) => {
    wx.request({
      url: BASE_URL + url,
      method: method || 'GET',
      data: data || {},
      header: buildHeader(),
      timeout: 15000, // 后端没启动时不要一直转圈，15 秒就报错
      success: (res) => unwrap(res, resolve, reject),
      fail: () => reject(new Error('连不上后端，请确认服务已启动：' + BASE_URL))
    });
  });
}

function get(url) {
  return request(url, 'GET');
}

function post(url, data) {
  return request(url, 'POST', data);
}

function put(url, data) {
  return request(url, 'PUT', data);
}

/**
 * 上传图片：小程序选出来的是本地临时路径（wxfile://...），没法直接给别人看，
 * 所以先传到后端换成 /files/xxx 这种相对路径，订单里存的是这个路径。
 * 注意 wx.uploadFile 只能用 POST + form-data，返回的 data 是字符串，需要自己 JSON.parse。
 */
function upload(filePath) {
  // 只带 Authorization：Content-Type 必须让小程序自己生成（里面带 multipart 的分隔符），手写会传坏
  const header = {};
  const token = getToken();
  if (token) header.Authorization = 'Bearer ' + token;

  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: BASE_URL + '/api/upload',
      filePath: filePath,
      // name 必须和后端 @RequestParam("file") 一致，写错后端收不到文件
      name: 'file',
      header: header,
      success: (res) => {
        let body = {};
        try {
          body = JSON.parse(res.data);
        } catch (e) {
          body = {};
        }
        unwrap({ statusCode: res.statusCode, data: body }, resolve, reject);
      },
      fail: () => reject(new Error('图片上传失败，请检查网络'))
    });
  });
}

/**
 * 图片地址：后端存的是 /files/xxx 这种相对路径（不暴露磁盘结构），
 * 小程序 <image> 需要完整地址，所以展示前统一拼上 BASE_URL。
 */
function imageUrl(path) {
  if (!path) return '';
  if (path.indexOf('http') === 0) return path; // 已经是完整地址就不重复拼
  return BASE_URL + path;
}

module.exports = {
  BASE_URL,
  imageUrl,
  getToken,
  setToken,
  clearToken,
  get,
  post,
  put,
  upload
};
