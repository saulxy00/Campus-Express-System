# 校园快递代取系统（Campus Express）

校园内快递代取平台。发布者付费发布取件任务并托管代取费，代取员接单取件、送达拍照，发布者确认收货后费用结算给代取员。

前后端分离：微信小程序（原生） + Spring Boot 3 + MySQL 8。

## 功能

| 模块 | 说明 |
|---|---|
| 发布订单 | 填收件人、取件点、送达地点、取件码，上传购买凭证；代取费由后端按重量计算并托管 |
| 接单大厅 | 查看他人发布的待接单，一键抢单（条件更新防并发重复接单） |
| 订单流转 | 待接单 → 已接单 → 配送中 → 已送达 → 已完成；支持取消、丢件处理 |
| 钱包 | 余额、充值、提现、流水；托管 / 结算 / 退款 / 赔付全部记账，可对账 |
| 站内消息 | 订单关键节点自动通知，含未读数 |
| 评价 | 确认收货后互评，`(order_no, rater_id)` 唯一索引防重复评价 |
| 实名认证 | 姓名 + 学号认证后才能发布与接单 |

## 技术栈

- 后端：Java 17、Spring Boot 3、MyBatis-Plus、MySQL 8
- 认证：token 存表（`t_token`）+ 拦截器统一校验，支持即时注销
- 前端：微信小程序原生（WXML / WXSS / JS）

## 目录结构

```
.
├── express/                      后端（Maven 项目）
│   ├── src/main/java/com/campus/express
│   │   ├── controller/           接口层：参数格式校验 + 取当前用户
│   │   ├── service/              业务层：状态流转、算价、事务、并发控制
│   │   ├── mapper/               数据访问（MyBatis-Plus BaseMapper）
│   │   ├── entity/ dto/ vo/      实体、入参、出参
│   │   ├── common/               Result、BizException、全局异常、UserContext
│   │   ├── config/               WebConfig：拦截器注册、上传目录映射
│   │   └── interceptor/          AuthInterceptor：token 校验
│   ├── src/main/resources/
│   │   ├── application-example.yml   配置模板（真实配置不提交）
│   │   └── mapper/                   Mapper XML（如有）
│   └── sql/schema.sql            建表脚本
├── miniprogram/                  小程序前端
│   ├── pages/                    页面（大厅、发布、详情、我的订单、钱包、消息等）
│   └── utils/
│       ├── api.js                请求封装：BASE_URL、token、统一解包
│       └── store.js              数据层：接口调用 + 字段映射
└── docs/                         接口文档、数据库脚本
```

## 快速开始

### 1. 导入数据库

```sql
CREATE DATABASE campus_express DEFAULT CHARACTER SET utf8mb4;
```

用 Navicat / 命令行执行 `express/sql/schema.sql`（或 `docs/campus_express.sql`，含全部 6 张表）。

### 2. 配置后端

```bash
cd express/src/main/resources
copy application-example.yml application.yml
```

编辑 `application.yml`，把 `password` 改成你自己的 MySQL 密码。

### 3. 启动后端

```bash
cd express
mvn -DskipTests package
java -jar target/express-0.0.1-SNAPSHOT.jar
```

验证：浏览器访问 <http://localhost:8080/api/ping>，返回 `{"code":0,"msg":"success","data":"pong"}`。

### 4. 打开小程序

1. 微信开发者工具 → 导入项目 → 选择 `miniprogram` 目录
2. 修改 `miniprogram/utils/api.js` 里的 `BASE_URL`：
   - 模拟器：`http://localhost:8080`
   - 真机：`http://<你电脑的局域网IP>:8080`（手机与电脑同一 WiFi）
3. 详情 → 本地设置 → 勾选「不校验合法域名」

首次进入会自动注册账号（设备号模拟登录），到「我的 → 编辑资料」填写手机号与实名信息后即可发布 / 接单。

## 接口一览

统一返回 `{ code, msg, data }`，`code = 0` 表示成功；`401` 表示 token 失效。

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/auth/dev-login | 设备号登录，返回 token 与用户信息 |
| GET / PUT | /api/me | 查询 / 修改个人资料 |
| POST | /api/me/verify | 实名认证 |
| POST | /api/me/logout | 退出登录 |
| POST | /api/upload | 上传图片，返回 `/files/xxx` |
| POST | /api/orders | 发布订单 |
| GET | /api/orders/hall | 接单大厅 |
| GET | /api/orders/mine?role=publisher\|courier | 我发布的 / 我接取的 |
| GET | /api/orders/{orderNo} | 订单详情 |
| POST | /api/orders/{orderNo}/accept | 抢单 |
| POST | /api/orders/{orderNo}/pickup | 确认出库 |
| POST | /api/orders/{orderNo}/deliver | 确认送达（需照片） |
| POST | /api/orders/{orderNo}/confirm | 确认收货（结算） |
| POST | /api/orders/{orderNo}/cancel | 取消订单（退款） |
| POST | /api/orders/{orderNo}/lost | 申请丢件（赔付） |
| GET | /api/orders/{orderNo}/reviews | 该订单的评价 |
| GET | /api/wallet | 钱包余额与流水 |
| POST | /api/wallet/recharge | 充值 |
| POST | /api/wallet/withdraw | 提现 |
| GET | /api/messages | 消息列表 |
| GET | /api/messages/unread-count | 未读数 |
| POST | /api/messages/{id}/read | 标记已读 |
| POST | /api/reviews | 提交评价 |

## 数据库设计

| 表 | 说明 |
|---|---|
| `t_user` | 用户、实名信息、余额 |
| `t_order` | 订单，主键为业务订单号（如 `KD20261219120026548`） |
| `t_wallet_flow` | 钱包流水，只追加；`balance_after` 记录操作后余额 |
| `t_message` | 站内消息 |
| `t_review` | 评价，`(order_no, rater_id)` 唯一 |
| `t_token` | 登录令牌，一账号一条，7 天过期 |

### 关键设计

1. **价格服务端计算**：发布接口的 DTO 中没有 `reward` 字段，代取费由 `priceFor(weight)` 计算，防止篡改请求体刷低价。
2. **并发安全**：抢单用条件更新 `WHERE status='待接单' AND courier_id IS NULL`；扣款用 `WHERE balance >= #{amount}`，由数据库行锁保证。
3. **资金托管**：发布即托管、确认收货才结算，取消 / 丢件自动退款，所有变动写流水，可对账。
4. **数据裁剪**：取件码、购买凭证、对方手机号在 VO 层按角色置空，避免前端隐藏式"假防护"。

## 说明

- 登录用 `deviceId` 模拟微信 `openid`（个人主体无法获取 `code2session` 权限），登录 / 鉴权 / 注销流程与真实微信登录一致，接入时只需替换生成 openid 的那一步。
- 支付为模拟：注册赠送 100 元体验金，充值为直接入账；托管、结算、退款、赔付的账务逻辑是完整实现的。
- `application.yml` 含本机数据库密码，已加入 `.gitignore`，仓库中只保留 `application-example.yml`。