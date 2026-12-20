// 全局数据层：订单、钱包、消息、用户资料全部来自后端接口
// 页面只调这里的方法，不直接调 api.js，也不直接读写 storage（token 除外），
// 这样换字段 / 换接口时只需要改这一个文件。
const api = require('./api');

// 后端状态是中文，页面里判断状态用的是英文 key，这里做一层翻译
const STATUS_KEY = {
  '待接单': 'pending',
  '已接单': 'taken',
  '配送中': 'picked',
  '已送达': 'done',
  '已完成': 'finished',
  '已取消': 'canceled'
};

// 页面展示用的中文文案，key 和页面里的英文状态一一对应
const STATUS_TEXT = {
  pending: '待接单',
  taken: '已接单',
  picked: '配送中',
  done: '已送达',
  finished: '已完成',
  canceled: '已取消'
};

// 计价规则（只用来在发单页先给用户看个预估，最终价格以后端算的为准）：
// ≤1kg 3 元；1-3kg 4 元；3-5kg 5 元；超 5kg 每超 1kg 加 1 元
function computePrice(weight) {
  const w = Number(weight) || 0;
  if (w <= 1) return 3;
  if (w <= 3) return 4;
  if (w <= 5) return 5;
  return 5 + Math.ceil(w - 5);
}

// ===== 登录 =====
// 后端用 deviceId 认设备：第一次进来自动建账号，所以小程序端不需要登录页，打开就能用
let loginPromise = null;

function deviceId() {
  let id = wx.getStorageSync('deviceId');
  if (!id) {
    id = 'dev-' + Date.now() + '-' + Math.floor(Math.random() * 10000);
    wx.setStorageSync('deviceId', id);
  }
  return id;
}

// 用户信息：后端返回 identityNo（学号）、verified（布尔），页面里叫 studentNo，这里统一转换
function toUser(vo) {
  return {
    id: vo.id,
    nickname: vo.nickname || '',
    studentNo: vo.identityNo || '',
    realName: vo.realName || '',
    phone: vo.phone || '',
    verified: !!vo.verified,
    balance: Number(vo.balance || 0)
  };
}

function saveMe(vo) {
  const user = toUser(vo);
  wx.setStorageSync('userInfo', user); // 同时存一份到本地，页面首屏不用等接口
  return user;
}

function login() {
  if (!loginPromise) {
    loginPromise = api.post('/api/auth/dev-login', { deviceId: deviceId() })
      .then((res) => {
        api.setToken(res.token);
        return saveMe(res.user);
      })
      .catch((err) => {
        // 登录失败必须清掉缓存，否则下次永远拿到同一个失败结果
        loginPromise = null;
        throw err;
      });
  }
  return loginPromise;
}

// 没有 token 就先登录（token 存在本地，第二次启动不用重新登录）
async function ensureLogin() {
  if (!api.getToken()) {
    await login();
  }
}

/**
 * 所有接口都走这里：
 *   1) 先保证已登录
 *   2) 遇到 401（token 过期）自动重新登录并重试一次，用户不用手动重进小程序
 */
async function call(fn) {
  await ensureLogin();
  try {
    return await fn();
  } catch (err) {
    if (!err.unauthorized) throw err;
    loginPromise = null;
    api.clearToken();
    await login();
    return await fn();
  }
}

// 页面在 onShow 里 await ready()，确保 getUser() 拿到的是真实用户
async function ready() {
  await ensureLogin();
  if (!getUser().id) {
    saveMe(await call(() => api.get('/api/me')));
  }
  return getUser();
}

// ===== 订单 =====
// 后端 OrderVO → 页面用的订单对象
// 字段名不同的地方都在这里对齐，页面（含 wxml）就不用改：
//   orderNo 当 id 用、point → from、building/room → to、pickCode → code、reward → price
function toOrder(vo) {
  const meId = getUser().id;
  const isPublisher = vo.publisherId === meId;
  const isCourier = vo.courierId === meId;

  return {
    // 页面用 id 传参（wx:key、data-id），订单号本身就是唯一主键，直接拿来当 id
    id: vo.orderNo,
    orderNo: vo.orderNo,

    // 页面靠 source 判断"这单是不是我发的"，接单按钮、"我的"标签都看它
    source: isPublisher ? 'published' : 'other',
    // 详情页按角色决定显示哪些按钮：publisher 我发的 / courier 我接的 / visitor 路人
    role: isPublisher ? 'publisher' : (isCourier ? 'courier' : 'visitor'),

    receiver: vo.receiver || '',
    from: vo.point || '',
    to: vo.room ? vo.building + ' ' + vo.room : (vo.building || ''),
    code: vo.pickCode || '',
    weight: vo.weight,
    declaredValue: vo.declaredValue,
    price: vo.reward,
    proof: api.imageUrl(vo.proofImage),
    deliverPhoto: api.imageUrl(vo.deliverImage),
    note: vo.remark || '',
    trackingNo: vo.trackingNo || '',

    status: STATUS_KEY[vo.status] || 'pending',
    statusText: vo.status,

    publisherName: vo.publisherName || '',
    publisherPhone: vo.publisherPhone || '',
    courierName: vo.courierName || '',
    courierPhone: vo.courierPhone || '',

    createTime: vo.createTime || '',
    acceptTime: vo.acceptTime || '',
    pickedAt: vo.pickedAt || '',
    deliverTime: vo.deliverTime || '',
    finishTime: vo.finishTime || '',

    review: vo.review
      ? {
          stars: vo.review.stars,
          content: vo.review.content || '',
          time: vo.review.createTime || ''
        }
      : null
  };
}

// 新的在前（时间是 "yyyy-MM-dd HH:mm" 字符串，直接比较就是对的）
function sortByTimeDesc(list) {
  return list.sort((a, b) => (a.createTime < b.createTime ? 1 : -1));
}

/**
 * 我看到的全部订单 = 接单大厅 + 我发布的 + 我接取的（按订单号去重）
 * 大厅页和"我的订单"页共用这一份数据，只是过滤条件不同。
 */
async function getOrders() {
  const [hall, published, accepted] = await Promise.all([
    call(() => api.get('/api/orders/hall')),
    call(() => api.get('/api/orders/mine?role=publisher')),
    call(() => api.get('/api/orders/mine?role=courier'))
  ]);

  const map = {};
  hall.concat(published, accepted).forEach((vo) => {
    map[vo.orderNo] = toOrder(vo);
  });

  return sortByTimeDesc(Object.keys(map).map((k) => map[k]));
}

// 我的订单：published 我发布的 / accepted 我接取的（一个接口两个视角，只改参数）
async function getMyOrders(type) {
  const role = type === 'published' ? 'publisher' : 'courier';
  const list = await call(() => api.get('/api/orders/mine?role=' + role));
  return list.map(toOrder);
}

// 订单详情：id 就是订单号
async function getOrder(id) {
  const vo = await call(() => api.get('/api/orders/' + id));
  return toOrder(vo);
}

/**
 * 发布订单：先把购买凭证上传换成 /files/xxx，再提交订单。
 * 代取费不传：后端按重量自己算，前端传的价格一律不认（防止改请求体刷低价）。
 * 取件地点/送达地点在页面里是一个输入框，后端是 point + building/room，
 * 所以整段送达地址放进 building，room 留空。
 */
async function publishOrder(form) {
  const proofImage = await call(() => api.upload(form.proof));

  const vo = await call(() => api.post('/api/orders', {
    receiver: form.receiver,
    point: form.from,
    building: form.to,
    room: '',
    weight: Number(form.weight),
    declaredValue: Number(form.value),
    pickCode: form.code,
    remark: form.note || '',
    proofImage: proofImage
  }));

  return toOrder(vo);
}

// 下面几个都是"改状态"的接口：后端会校验当前状态、算钱、发消息，前端只管调用
function acceptOrder(id) {
  return call(() => api.post('/api/orders/' + id + '/accept')).then(toOrder);
}

function pickupOrder(id) {
  return call(() => api.post('/api/orders/' + id + '/pickup')).then(toOrder);
}

// 送达：照片同样是先上传再提交（后端要求 /files/ 开头的路径）
async function deliverOrder(id, photo) {
  const deliverImage = await call(() => api.upload(photo));
  const vo = await call(() => api.post('/api/orders/' + id + '/deliver', { deliverImage }));
  return toOrder(vo);
}

function confirmOrder(id) {
  return call(() => api.post('/api/orders/' + id + '/confirm')).then(toOrder);
}

function cancelOrder(id) {
  return call(() => api.post('/api/orders/' + id + '/cancel')).then(toOrder);
}

// 评价：后端按订单关系自己判断"我是发布者还是代取员"，前端只给单号、星级、内容
function saveReview(id, review) {
  return call(() => api.post('/api/reviews', {
    orderNo: id,
    stars: review.stars,
    content: review.content || ''
  }));
}

// ===== 钱包 =====
// 流水类型 → 中文标题（后端的 type 是英文枚举）
const FLOW_TITLE = {
  escrow: '发布订单托管',
  refund: '订单取消退款',
  income: '代取收入',
  recharge: '充值',
  withdraw: '提现'
};

function toWallet(vo) {
  return {
    balance: Number(vo.balance || 0),
    totalIncome: Number(vo.totalIncome || 0),
    records: (vo.flows || []).map((f) => ({
      id: f.id,
      title: FLOW_TITLE[f.type] || f.remark || '账户变动',
      amount: Number(f.amount || 0),
      time: f.createTime || '',
      orderNo: f.orderNo || ''
    }))
  };
}

async function getWallet() {
  return toWallet(await call(() => api.get('/api/wallet')));
}

// 充值 / 提现（演示用，不对接真实支付；金额由后端校验上下限和余额）
async function recharge(amount) {
  return toWallet(await call(() => api.post('/api/wallet/recharge', { amount })));
}

async function withdraw(amount) {
  return toWallet(await call(() => api.post('/api/wallet/withdraw', { amount })));
}

// ===== 消息 =====
async function getMessages() {
  const list = await call(() => api.get('/api/messages'));
  return list.map((m) => ({
    id: m.id,
    title: m.title,
    content: m.content || '',
    orderNo: m.orderNo || '',
    read: !!m.read,
    time: m.createTime || ''
  }));
}

function unreadCount() {
  return call(() => api.get('/api/messages/unread-count'));
}

function markRead(id) {
  return call(() => api.post('/api/messages/' + id + '/read'));
}

// ===== 用户 =====
const DEFAULT_USER = {
  nickname: '同学',
  studentNo: '',
  realName: '',
  phone: '',
  verified: false
};

function getUser() {
  return Object.assign({}, DEFAULT_USER, wx.getStorageSync('userInfo') || {});
}

/**
 * 保存资料：
 *   昵称、手机号 → PUT /api/me
 *   真实姓名 + 学号 → POST /api/me/verify（实名，只有一次机会，后端校验学号唯一）
 * 后端把"实名"做成独立接口，是因为它涉及身份审核，不该和改昵称混在一起。
 */
async function saveUser(patch) {
  let vo = await call(() => api.put('/api/me', {
    nickname: patch.nickname,
    phone: patch.phone
  }));

  if (patch.realName && patch.studentNo) {
    vo = await call(() => api.post('/api/me/verify', {
      realName: patch.realName,
      identityNo: patch.studentNo
    }));
  }

  return saveMe(vo);
}

module.exports = {
  STATUS_TEXT,
  computePrice,
  login,
  ready,
  getOrders,
  getMyOrders,
  getOrder,
  publishOrder,
  acceptOrder,
  pickupOrder,
  deliverOrder,
  confirmOrder,
  cancelOrder,
  saveReview,
  getWallet,
  recharge,
  withdraw,
  getMessages,
  unreadCount,
  markRead,
  getUser,
  saveUser
};
