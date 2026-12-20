package com.campus.express.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单返回体（大厅、我的订单、详情共用一套结构）。
 * 手机号按“看的人”动态返回：出库(pickedAt)之后交易双方才互相可见，路人拿到 null，判断在 OrderService#buildVO。
 * review 只是“发布者评代取员”那一条，双方完整评价走 GET /api/orders/{orderNo}/reviews。
 */
public record OrderVO(
        String orderNo,
        String receiver,

        Long publisherId,
        String publisherName,
        String publisherPhone,

        Long courierId,
        String courierName,
        String courierPhone,

        String point,
        String building,
        String room,
        BigDecimal weight,
        BigDecimal declaredValue,
        BigDecimal reward,
        String status,

        String pickCode,
        String trackingNo,
        String remark,
        String proofImage,
        String photo,

        String deliverImage,
        String courierNote,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime deliverTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime pickedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime acceptTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime finishTime,

        String cancelReason,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime createTime,

        ReviewVO review
) {
}
