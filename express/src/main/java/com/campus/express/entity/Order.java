package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体：一行 = 一次代取委托。主键用订单号（KD+日期+序号）而不是自增 id，报单号就能唯一定位。
 * 金额一律 BigDecimal 不用 double：double 是二进制浮点，0.1+0.2 会得到 0.30000000000000004，算钱不能这么干。
 * 状态流转：待接单 → 已接单 → 配送中 → 已送达 → 已完成；中途可取消并退款。
 */
@Data
@TableName("t_order")
public class Order {

    /** IdType.INPUT：主键由代码生成后传进去，数据库不自增 */
    @TableId(value = "order_no", type = IdType.INPUT)
    private String orderNo;

    private Long publisherId;      // 发布者（付钱的人）
    private Long courierId;        // 代取员，抢单前是 null
    private String receiver;       // 收件人姓名（列表和详情都要展示）

    private String pickPoint;      // 取件点（驿站名）
    private String building;       // 送达楼栋
    private String room;           // 房间号

    private BigDecimal weight;        // 重量(kg)，唯一计价依据
    private BigDecimal declaredValue; // 申报物品价值(0.01-200)
    private BigDecimal reward;        // 代取费，后端按重量重算，前端传什么都不信

    private String status;

    private String pickCode;       // 取件码：只有代取员能看到
    private String trackingNo;     // 快递单号
    private String remark;         // 发布者备注
    private String proofImage;     // 购买凭证，一律必传
    private String photo;          // 面单照片（可选，便于 OCR 识别）
    private String courierNote;    // 代取员送达留言
    private String deliverImage;   // 送达照片，送达时必传

    private LocalDateTime deliverTime; // 送达时间
    private LocalDateTime pickedAt;    // 出库时间：手机号可见的判定起点
    private LocalDateTime acceptTime;  // 抢单时间
    private LocalDateTime finishTime;  // 完成时间

    private String cancelReason;
    private LocalDateTime createTime;
}
