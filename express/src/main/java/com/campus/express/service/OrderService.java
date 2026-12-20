package com.campus.express.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.express.common.BizException;
import com.campus.express.dto.DeliverDTO;
import com.campus.express.dto.OrderCreateDTO;
import com.campus.express.entity.Order;
import com.campus.express.entity.Review;
import com.campus.express.entity.User;
import com.campus.express.mapper.OrderMapper;
import com.campus.express.mapper.ReviewMapper;
import com.campus.express.mapper.UserMapper;
import com.campus.express.vo.OrderVO;
import com.campus.express.vo.ReviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单业务层：整个系统的主干，所有状态流转都集中在这一个类里。
 *
 * 状态机（每个方法的入口状态 → 出口状态是死的，前端改不了）：
 *   待接单 -accept-> 已接单 -pickup-> 配送中 -deliver-> 已送达 -confirm-> 已完成
 *        |
 *   cancel(退款)
 *
 * 钱的走向（全部通过 WalletService，不直接改余额）：
 *   publish 发布者 -reward（托管）；confirm 代取员 +reward（结算）；
 *   cancel 发布者 +reward（退款）
 *
 * 关键设计：改状态、动钱、记流水、发消息必须整体回滚，所以状态方法全都 @Transactional；
 * 抢单用条件更新（WHERE status='待接单'）交给数据库行锁，避免“先查再改”重复接单。
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    // 状态常量：全项目统一用这几个字符串，避免手写错字
    public static final String PENDING    = "待接单";
    public static final String ACCEPTED   = "已接单";
    public static final String DELIVERING = "配送中";
    public static final String DELIVERED  = "已送达";
    public static final String FINISHED   = "已完成";
    public static final String CANCELED   = "已取消";

    private static final String ROLE_PUBLISHER = "publisher";
    private static final String ROLE_COURIER = "courier";

    private final OrderMapper orderMapper;
    private final UserMapper userMapper;
    private final ReviewMapper reviewMapper;
    private final WalletService walletService;
    private final MessageService messageService;

    // ---------- 一、发布订单 ----------

    /**
     * 发布订单：校验身份 → 后端算价 → 落库 → 扣托管 → 发消息。
     * 三个前置条件：已实名、有手机号、余额够付代取费（钱先托管，付不起就不让发）。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO publish(Long userId, OrderCreateDTO dto) {
        User publisher = requireUser(userId);
        requireVerified(publisher, "发布订单");
        requirePhone(publisher);
        if (dto.weight() == null || dto.weight().signum() <= 0) {
            throw new BizException("请填写正确的重量");
        }
        // 价格只认后端计算结果，前端传的 reward 一律忽略
        BigDecimal reward = priceFor(dto.weight());
        String orderNo = newOrderNo();
        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setPublisherId(userId);
        order.setReceiver(dto.receiver());
        order.setPickPoint(dto.point());
        order.setBuilding(dto.building());
        order.setRoom(dto.room());
        order.setWeight(dto.weight());
        order.setDeclaredValue(dto.declaredValue());
        order.setReward(reward);
        order.setStatus(PENDING);
        order.setPickCode(dto.pickCode());
        order.setTrackingNo(dto.trackingNo());
        order.setRemark(dto.remark());
        order.setProofImage(dto.proofImage());
        order.setPhoto(dto.photo());
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);
        // 扣托管：余额不足抛 BizException，事务回滚，上面插入的订单也一起撤销
        walletService.escrow(userId, reward, orderNo);
        messageService.send(userId, "发布成功",
                "订单 " + orderNo + " 已发布，代取费 ¥" + reward + " 已托管，等待代取员接单",
                "ORDER", orderNo);
        return detail(userId, orderNo);
    }

    /**
     * 按重量计价（与前端展示规则一致，但以这里为准）：
     *   ≤1kg       3 元
     *   1-3kg      4 元
     *   3-5kg      5 元
     *   >5kg       5 元 + 每超过 1kg 加 1 元（不足 1kg 按 1kg 算）
     */
    public static BigDecimal priceFor(BigDecimal weight) {
        double w = weight.doubleValue();
        int price;
        if (w <= 1) {
            price = 3;
        } else if (w <= 3) {
            price = 4;
        } else if (w <= 5) {
            price = 5;
        } else {
            price = 5 + (int) Math.ceil(w - 5);
        }
        return BigDecimal.valueOf(price).setScale(2, RoundingMode.HALF_UP);
    }

    private String newOrderNo() {
        // KD + 年月日时分秒 + 3 位随机数：可读且基本不撞号
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "KD" + ts + ThreadLocalRandom.current().nextInt(100, 1000);
    }

    // ---------- 二、查询：大厅 / 我发布的 / 我接的 / 详情 ----------

    /** 接单大厅：只返回“待接单”，并排除自己发布的单（自己的单在“我发布的”里看）。 */
    public List<OrderVO> hall(Long viewerId) {
        return assemble(orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getStatus, PENDING)
                .ne(Order::getPublisherId, viewerId)
                .orderByDesc(Order::getCreateTime)), viewerId);
    }

    /** 我发布的订单（全部状态，新的在前） */
    public List<OrderVO> myPublished(Long viewerId) {
        return assemble(orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getPublisherId, viewerId)
                        .orderByDesc(Order::getCreateTime)), viewerId);
    }

    /** 我接的订单（已经抢到手，不含还没接的） */
    public List<OrderVO> myAccepted(Long viewerId) {
        return assemble(orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getCourierId, viewerId)
                        .orderByDesc(Order::getCreateTime)), viewerId);
    }

    public OrderVO detail(Long viewerId, String orderNo) {
        Order order = requireOrder(orderNo);
        return assemble(List.of(order), viewerId).get(0);
    }

    // ---------- 三、抢单 ----------

    /**
     * 抢单：只能抢别人的、待接单的单。
     * 防并发靠把 status='待接单' 和 courier_id IS NULL 写进 UPDATE 的 WHERE，影响 0 行即失败。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO accept(Long userId, String orderNo) {
        User courier = requireUser(userId);
        requireVerified(courier, "接单");
        requirePhone(courier);
        Order order = requireOrder(orderNo);
        if (order.getPublisherId().equals(userId)) {
            throw new BizException("不能接自己发布的订单");
        }
        if (!PENDING.equals(order.getStatus())) {
            throw new BizException("手慢了，这单已经被接走");
        }
        Order patch = new Order();
        patch.setCourierId(userId);
        patch.setStatus(ACCEPTED);
        patch.setAcceptTime(LocalDateTime.now());
        int rows = orderMapper.update(patch, new LambdaUpdateWrapper<Order>()
                .eq(Order::getOrderNo, orderNo)
                .eq(Order::getStatus, PENDING)
                .isNull(Order::getCourierId));
        if (rows == 0) {
            // 条件没命中：在“查询”和“更新”之间被别人抢走了
            throw new BizException("手慢了，这单已经被接走");
        }
        messageService.send(order.getPublisherId(), "订单已被接单",
                "订单 " + orderNo + " 已被 " + courier.getNickname() + " 接单，等待出库",
                "ORDER", orderNo);
        return detail(userId, orderNo);
    }

    // ---------- 四、出库（驿站取到件） ----------

    /**
     * 出库：代取员在驿站拿到快递后点“已取件”，这是整单的时间原点。
     * pickedAt 一写入，责任就转移：双方才互相可见手机号。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO pickup(Long userId, String orderNo) {
        Order order = requireOrder(orderNo);
        if (order.getCourierId() == null || !order.getCourierId().equals(userId)) {
            throw new BizException("只有接单的代取员才能确认出库");
        }
        if (!ACCEPTED.equals(order.getStatus())) {
            throw new BizException("当前状态不能出库");
        }
        order.setStatus(DELIVERING);
        order.setPickedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        // 出库后取件码对发布者也不再有意义，这里只通知进展，不透传取件码
        messageService.send(order.getPublisherId(), "快递已出库",
                "订单 " + orderNo + " 的代取员已在驿站取件，正在配送中",
                "ORDER", orderNo);
        messageService.send(userId, "已确认出库",
                "订单 " + orderNo + " 已出库，请尽快送达",
                "ORDER", orderNo);
        return detail(userId, orderNo);
    }

    // ---------- 五、送达 ----------

    /**
     * 送达：代取员上传送达照片 + 可选留言。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO deliver(Long userId, String orderNo, DeliverDTO dto) {
        Order order = requireOrder(orderNo);
        if (order.getCourierId() == null || !order.getCourierId().equals(userId)) {
            throw new BizException("只有接单的代取员才能提交送达");
        }
        if (!DELIVERING.equals(order.getStatus())) {
            throw new BizException("当前状态不能提交送达");
        }
        if (dto.deliverImage() == null || dto.deliverImage().isBlank()) {
            throw new BizException("请上传送达照片");
        }
        order.setStatus(DELIVERED);
        order.setDeliverImage(dto.deliverImage());
        order.setCourierNote(dto.courierNote());
        order.setDeliverTime(LocalDateTime.now());
        orderMapper.updateById(order);
        messageService.send(order.getPublisherId(), "快递已送达",
                "订单 " + orderNo + " 代取员已送达并上传照片，请确认收货",
                "ORDER", orderNo);
        return detail(userId, orderNo);
    }

    // ---------- 六、发布者确认收货（结算） ----------

    /**
     * 确认收货：托管的代取费结算给代取员。
     * 钱要等发布者确认才给：出库就付，代取员可能拿了东西不送；送达就付，发布者可能还没拿到。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO confirm(Long userId, String orderNo) {
        Order order = requireOrder(orderNo);
        if (!order.getPublisherId().equals(userId)) {
            throw new BizException("只有发布者可以确认收货");
        }
        if (!DELIVERED.equals(order.getStatus())) {
            throw new BizException("当前状态不能确认收货");
        }
        order.setStatus(FINISHED);
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);
        walletService.income(order.getCourierId(), order.getReward(), orderNo);
        messageService.send(order.getCourierId(), "收益到账",
                "订单 " + orderNo + " 的代取费 ¥" + order.getReward() + " 已到账",
                "WALLET", orderNo);
        return detail(userId, orderNo);
    }

    // ---------- 七、取消 ----------

    /**
     * 发布者主动取消：只有“还没人接”的单能取消，全额退款。
     * 已被接单不允许随便取消（代取员可能已在路上），避免零成本毁约。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderVO cancel(Long userId, String orderNo) {
        Order order = requireOrder(orderNo);
        if (!order.getPublisherId().equals(userId)) {
            throw new BizException("只有发布者可以取消订单");
        }
        if (!PENDING.equals(order.getStatus())) {
            throw new BizException("订单已被接单，不能直接取消");
        }
        order.setStatus(CANCELED);
        order.setCancelReason("发布者主动取消");
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);
        walletService.refund(userId, order.getReward(), orderNo, "订单 " + orderNo + " 取消退款");
        messageService.send(userId, "订单已取消",
                "订单 " + orderNo + " 已取消，代取费 ¥" + order.getReward() + " 已退回",
                "ORDER", orderNo);
        return detail(userId, orderNo);
    }

    // =============================================================
    // 八、实体 → VO（含“看的人是谁”的权限裁剪）
    //    作用：数据库查出来的是 Order 实体（一行记录，只有 id 和值），
    //         前端要的是 OrderVO（带昵称、手机号、评价，并且按身份隐藏敏感字段）。
    //         这一节负责把“原始行”翻译成“页面能直接用的对象”。
    //    关键点：所有列表、详情接口最后都会经过这里，
    //           所以权限裁剪只写一遍，就不会漏掉某个接口。
    // =============================================================

    /**
     * 批量把订单实体转成 VO。
     *
     * 为什么不直接在循环里查用户？
     *   假设列表有 10 条订单：
     *     错误写法 = 1 次查订单 + 每条查发布者 + 每条查代取员 + 每条查评价 = 31 次 SQL
     *     这种“拿到列表后，再为每一行单独查关联数据”的问题叫 N+1 查询，
     *     列表越长越慢，是数据库性能最常见的坑。
     *   正确写法（本方法）= 先把所有需要的 id 收集起来一次性查回来放进 Map，
     *     循环里只做内存查询，固定 3 次 SQL，和列表长度无关。
     *
     * @param orders   数据库查出来的订单列表
     * @param viewerId 当前看这个列表的人（来自 token，不是前端传的）
     */
    private List<OrderVO> assemble(List<Order> orders, Long viewerId) {
        // 空列表直接返回：后面不用到处判空，也避免 selectBatchIds 收到空集合报错
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }

        // ---------- 第一步：收集这批订单涉及到的所有用户 id ----------
        // 用 Set 而不是 List：同一个人可能是多条订单的发布者或代取员，
        // Set 自动去重，避免生成 IN (3,3,3) 这种重复值。
        Set<Long> userIds = new HashSet<>();
        for (Order o : orders) {
            userIds.add(o.getPublisherId());          // 发布者一定有
            if (o.getCourierId() != null) {           // 还没人接的单没有代取员
                userIds.add(o.getCourierId());
            }
        }

        // ---------- 第二步：一条 SQL 查回所有用户，存成 “id → 用户” 的 Map ----------
        // 之后 users.get(id) 就是内存里取值，不再访问数据库。
        Map<Long, User> users = new HashMap<>();
        for (User u : userMapper.selectBatchIds(userIds)) {
            users.put(u.getId(), u);
        }

        // ---------- 第三步：一条 SQL 查回评价（详情页要显示“发布者给代取员的评分”）----------
        // 只取 ROLE_PUBLISHER 这一方写的：一单最多一条，避免两条互相覆盖。
        List<String> orderNos = orders.stream().map(Order::getOrderNo).toList();
        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .in(Review::getOrderNo, orderNos)       // WHERE order_no IN (...)
                .eq(Review::getRole, ROLE_PUBLISHER));  // AND role = 'publisher'
        // key 用订单号：一个订单最多一条发布者评价，直接按订单号索引
        Map<String, Review> reviewMap = new HashMap<>();
        for (Review r : reviews) {
            reviewMap.put(r.getOrderNo(), r);
        }

        // ---------- 第四步：循环拼装，全部从两个 Map 里取，不再碰数据库 ----------
        List<OrderVO> result = new ArrayList<>(orders.size());
        for (Order o : orders) {
            result.add(buildVO(o,
                    users.get(o.getPublisherId()),                                 // 发布者
                    o.getCourierId() == null ? null : users.get(o.getCourierId()), // 代取员（可能还没人接）
                    viewerId,                                                      // 给谁看，决定隐藏哪些字段
                    reviewMap.get(o.getOrderNo()),                                 // 这一单的发布者评价（可能没有）
                    users));                                                       // 传给评价补昵称用
        }
        return result;
    }

    /**
     * 单个订单转 VO，核心是“同一个字段，不同人看到的内容不一样”。
     *
     * 参数说明：
     *   o               数据库里的订单行
     *   publisher       发布者（assemble 已经查好；为 null 说明用户被删了）
     *   courier         代取员（还没接单时为 null）
     *   viewerId        当前查看者，来自 token
     *   publisherReview 这一单的发布者评价（没有则为 null）
     *   users           id → 用户，只给 toReviewVO 补昵称用
     */
    private OrderVO buildVO(Order o, User publisher, User courier, Long viewerId,
                            Review publisherReview, Map<Long, User> users) {
        // 裁剪开关 1：我是不是这笔交易的当事人（发布者 或 代取员）
        // 必须用 equals 而不是 ==：Long 是对象，超出 -128~127 后 == 比的是地址
        boolean participant = viewerId != null
                && (viewerId.equals(o.getPublisherId())
                || (o.getCourierId() != null && viewerId.equals(o.getCourierId())));
        // 裁剪开关 2：有没有真的去取件（pickedAt 有值 = 已出库）
        // 手机号比取件码更严：既要是当事人，还要已出库，双方才互相可见。
        // 理由：接了单还没出门就有可能取消，这时没必要暴露双方手机号。
        boolean canSeePhone = participant && o.getPickedAt() != null;

        // 敏感字段集中在这里决定“给真值还是给 null”。
        // 前端拿到的是 null，而不是“拿到了但界面上隐藏”，改请求也看不到。
        String pickCode = participant ? o.getPickCode() : null;      // 取件码：只有当事人能看
        String proofImage = participant ? o.getProofImage() : null;  // 购买凭证：同上
        String publisherPhone = canSeePhone && publisher != null ? publisher.getPhone() : null;
        String courierPhone = canSeePhone && courier != null ? courier.getPhone() : null;

        // 评价也是“实体 → VO”，顺便把评价人昵称补上
        ReviewVO reviewVO = publisherReview == null ? null : toReviewVO(publisherReview, users);

        // 逐字段装配。顺序必须和 OrderVO 的构造参数完全一致（record 没有 setter，只能按顺序传）
        return new OrderVO(
                // --- 订单基本信息 ---
                o.getOrderNo(),                 // 订单号（前端拿它当 id 用）
                o.getReceiver(),                // 收件人姓名
                // --- 发布者信息 ---
                o.getPublisherId(),
                publisher == null ? null : publisher.getNickname(),
                publisherPhone,                 // 已裁剪：非当事人 / 未出库时为 null
                // --- 代取员信息 ---
                o.getCourierId(),               // 还没人接时为 null
                courier == null ? null : courier.getNickname(),
                courierPhone,                   // 已裁剪
                // --- 地址信息 ---
                o.getPickPoint(),               // 取件点（驿站 / 快递柜）
                o.getBuilding(),                // 送达楼栋
                o.getRoom(),                    // 房间号
                // --- 金额信息 ---
                o.getWeight(),
                o.getDeclaredValue(),           // 申报价值
                o.getReward(),                  // 代取费（后端按重量算的，不是前端传的）
                // --- 状态 ---
                o.getStatus(),                  // 中文：待接单/已接单/配送中/已送达/已完成/已取消
                // --- 敏感字段（已裁剪）---
                pickCode,                       // 取件码
                o.getTrackingNo(),              // 快递单号（不敏感，不裁剪）
                o.getRemark(),                  // 备注
                proofImage,                     // 购买凭证
                participant ? o.getPhoto() : null,  // 面单照片，和凭证一样只给当事人
                // --- 送达相关 ---
                o.getDeliverImage(),            // 送达照片（交付凭证，发布者要看到）
                o.getCourierNote(),             // 送达留言
                o.getDeliverTime(),
                // --- 时间线 ---
                o.getPickedAt(),                // 出库时间（同时是“能看手机号”的开关）
                o.getAcceptTime(),              // 接单时间
                o.getFinishTime(),              // 完成 / 取消时间
                o.getCancelReason(),            // 取消原因
                o.getCreateTime(),              // 发布时间
                // --- 评价（可能为 null）---
                reviewVO);
    }

    /**
     * 评价实体 → VO，顺便把评价人/被评价人的昵称填上。
     * 评价表里只存 id，直接返回前端只能显示“用户 3 评价了用户 5”，
     * 所以这里用 assemble 传进来的 users Map 补昵称，不额外查库。
     */
    private ReviewVO toReviewVO(Review r, Map<Long, User> users) {
        User rater = users.get(r.getRaterId());     // 谁评的
        User target = users.get(r.getTargetId());   // 评的谁
        return new ReviewVO(r.getId(), r.getOrderNo(), r.getRaterId(),
                rater == null ? null : rater.getNickname(),                     // 评价人昵称
                r.getTargetId(), target == null ? null : target.getNickname(),  // 被评人昵称
                r.getRole(), r.getStars(), r.getContent(), r.getCreateTime());
    }

    // =============================================================
    // 九、通用校验小工具
    //    这四个方法被 publish / accept / pickup / deliver / confirm / cancel 反复调用。
    //    统一成“返回对象 + 不通过就抛 BizException”的写法，好处是：
    //      1) 调用处只写一行，不用每次都写 if + return
    //      2) 提示语只有一份，改文案只改这里
    //      3) 校验顺序统一：先有人 → 再实名 → 再手机号 → 再订单
    // =============================================================

    /** 查用户并检查状态：不存在、被禁用都直接抛异常；正常则把用户返回，供调用方复用 */
    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        // status 为 0 表示禁用；null 当正常处理，兼容老数据没写这个字段值的情况
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException("账号已被禁用");
        }
        return user;
    }

    /**
     * 实名检查：verified 必须是 1。
     *
     * @param action 当前要做的动作（“接单”“发布订单”），拼进提示语里更具体
     */
    private void requireVerified(User user, String action) {
        if (user.getVerified() == null || user.getVerified() != 1) {
            throw new BizException("请先完成实名认证，再" + action);
        }
    }

    /** 手机号检查：出库后双方要打电话，所以接单前必须填；isBlank 把“全是空格”也算没填 */
    private void requirePhone(User user) {
        if (user.getPhone() == null || user.getPhone().isBlank()) {
            throw new BizException("请先在个人资料中填写手机号，出库后双方需要联系");
        }
    }

    /** 查订单：查不到就抛“订单不存在”，避免后面拿着 null 继续执行、变成空指针 500 */
    private Order requireOrder(String orderNo) {
        Order order = orderMapper.selectById(orderNo);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        return order;
    }
}
