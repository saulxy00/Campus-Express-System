package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.dto.DeliverDTO;
import com.campus.express.dto.OrderCreateDTO;
import com.campus.express.service.OrderService;
import com.campus.express.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单接口：发布、列表、详情与全部状态流转，都在 /api/orders 下并由 AuthInterceptor 验票。
 * 分层边界：Controller 只做参数格式校验 + 取当前用户 + 调 Service，业务规则（实名/余额/状态/并发）全在 OrderService。
 * 前端入参标记：【接收·路径】URL 路径 / 【接收·查询】? 后参数 / 【接收·请求体】JSON body / 【接收·表单文件】multipart。
 * 身份不靠参数传：AuthInterceptor 解析 Authorization 头 → UserContext → 各方法 UserContext.get()。
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    /** 物品价值上限 200 元：太低不现实，太高也不符合校园代取的实际情况 */
    private static final BigDecimal MAX_DECLARED_VALUE = new BigDecimal("200");
    private static final BigDecimal MIN_DECLARED_VALUE = new BigDecimal("0.01");
    /** 重量上限 50kg，超过就不该由个人代取了 */
    private static final BigDecimal MAX_WEIGHT = new BigDecimal("50");

    private final OrderService orderService;

    /** POST /api/orders 发布订单：请求体里没有 reward，代取费一律由后端按 weight 算 */
    @PostMapping
    public Result<OrderVO> publish(@RequestBody OrderCreateDTO dto) {   // 【接收·请求体】JSON：OrderCreateDTO 全部字段
        if (dto == null) {
            return Result.fail("参数不能为空");
        }
        String receiver = trim(dto.receiver());
        String point = trim(dto.point());
        String building = trim(dto.building());
        String room = trim(dto.room());
        String pickCode = trim(dto.pickCode());
        String trackingNo = trim(dto.trackingNo());
        String proofImage = trim(dto.proofImage());
        String photo = trim(dto.photo());
        String remark = trim(dto.remark());
        if (receiver.isEmpty() || receiver.length() > 20) {
            return Result.fail("请填写收件人（20 字以内）");
        }
        if (point.isEmpty()) {
            return Result.fail("请选择取件点");
        }
        if (point.length() > 50) {
            return Result.fail("取件点名称过长");
        }
        if (building.isEmpty() || building.length() > 30) {
            return Result.fail("请填写送达地点（30 字以内）");
        }
        // 房间号是可选补充：送达地点本身已经是一个完整地址时不必再拆开填
        if (room.length() > 20) {
            return Result.fail("房间号（20 字以内）");
        }
        if (dto.weight() == null || dto.weight().signum() <= 0) {
            return Result.fail("请填写正确的重量");
        }
        if (dto.weight().compareTo(MAX_WEIGHT) > 0) {
            return Result.fail("重量不能超过 50kg");
        }
        // 物品价值必填且限区间：空着或乱填都影响订单信息的完整性
        if (dto.declaredValue() == null
                || dto.declaredValue().compareTo(MIN_DECLARED_VALUE) < 0
                || dto.declaredValue().compareTo(MAX_DECLARED_VALUE) > 0) {
            return Result.fail("物品价值需在 0.01 - 200 元之间");
        }
        if (pickCode.isEmpty() || pickCode.length() > 32) {
            return Result.fail("请填写取件码（32 字以内）");
        }
        // 快递单号可选：小程序发布表单没有这一项，留空存空串（该列是 NOT NULL）
        if (trackingNo.length() > 40) {
            return Result.fail("快递单号（40 字以内）");
        }
        // 购买凭证一律必传：不管多少钱的单，没有凭证就无法证明物品真实价值
        if (proofImage.isEmpty()) {
            return Result.fail("请上传购买凭证");
        }
        if (!proofImage.startsWith("/files/")) {
            return Result.fail("购买凭证路径不合法");
        }
        if (!photo.isEmpty() && !photo.startsWith("/files/")) {
            return Result.fail("面单照片路径不合法");
        }
        if (remark.length() > 200) {
            return Result.fail("备注不能超过 200 字");
        }
        OrderCreateDTO clean = new OrderCreateDTO(receiver, point, building, room, dto.weight(),
                dto.declaredValue(), pickCode, trackingNo, proofImage,
                photo.isEmpty() ? null : photo, remark.isEmpty() ? null : remark);
        return Result.ok(orderService.publish(UserContext.get(), clean));
    }

    /** GET /api/orders/hall —— 接单大厅（只含别人发布的待接单） */
    @GetMapping("/hall")
    public Result<List<OrderVO>> hall() {
        return Result.ok(orderService.hall(UserContext.get()));
    }

    /** GET /api/orders/mine?role=publisher|courier —— 一个接口两种视角，前端 Tab 切换只改参数 */
    @GetMapping("/mine")
    public Result<List<OrderVO>> mine(@RequestParam(defaultValue = "publisher") String role) {   // 【接收·查询】?role=publisher|courier
        Long userId = UserContext.get();
        if ("courier".equalsIgnoreCase(role)) {
            return Result.ok(orderService.myAccepted(userId));
        }
        return Result.ok(orderService.myPublished(userId));
    }

    /** GET /api/orders/{orderNo} 订单详情 */
    @GetMapping("/{orderNo}")
    public Result<OrderVO> detail(@PathVariable String orderNo) {   // 【接收·路径】{orderNo}
        return Result.ok(orderService.detail(UserContext.get(), orderNo));
    }

    /** POST /api/orders/{orderNo}/accept 抢单 */
    @PostMapping("/{orderNo}/accept")
    public Result<OrderVO> accept(@PathVariable String orderNo) {   // 【接收·路径】{orderNo}（无请求体）
        return Result.ok(orderService.accept(UserContext.get(), orderNo));
    }

    /** POST /api/orders/{orderNo}/pickup 出库（记出库时间，之后双方可见手机号） */
    @PostMapping("/{orderNo}/pickup")
    public Result<OrderVO> pickup(@PathVariable String orderNo) {   // 【接收·路径】{orderNo}（无请求体）
        return Result.ok(orderService.pickup(UserContext.get(), orderNo));
    }

    /** POST /api/orders/{orderNo}/deliver 送达（必传送达照片） */
    @PostMapping("/{orderNo}/deliver")
    public Result<OrderVO> deliver(@PathVariable String orderNo, @RequestBody DeliverDTO dto) {   // 【接收·路径】{orderNo} + 【接收·请求体】deliverImage / courierNote
        if (dto == null || dto.deliverImage() == null || dto.deliverImage().isBlank()) {
            return Result.fail("请上传送达照片");
        }
        if (!dto.deliverImage().startsWith("/files/")) {
            return Result.fail("送达照片路径不合法");
        }
        String note = trim(dto.courierNote());
        if (note.length() > 100) {
            return Result.fail("留言不能超过 100 字");
        }
        return Result.ok(orderService.deliver(UserContext.get(), orderNo,
                new DeliverDTO(dto.deliverImage(), note.isEmpty() ? null : note)));
    }

    /** POST /api/orders/{orderNo}/confirm 发布者确认收货（结算代取费） */
    @PostMapping("/{orderNo}/confirm")
    public Result<OrderVO> confirm(@PathVariable String orderNo) {   // 【接收·路径】{orderNo}（无请求体）
        return Result.ok(orderService.confirm(UserContext.get(), orderNo));
    }

    /** POST /api/orders/{orderNo}/cancel 发布者取消（仅待接单，全额退款） */
    @PostMapping("/{orderNo}/cancel")
    public Result<OrderVO> cancel(@PathVariable String orderNo) {   // 【接收·路径】{orderNo}（无请求体）
        return Result.ok(orderService.cancel(UserContext.get(), orderNo));
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
