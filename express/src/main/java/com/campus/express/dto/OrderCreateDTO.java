package com.campus.express.dto;

import java.math.BigDecimal;

/**
 * 发布订单入参。故意没有 reward 字段：价格必须由后端按重量重算，前端传多少钱一概不信，
 * 否则改一下请求体就能用 0.01 元让别人代取 50kg 的包裹。
 * point 取件点；building/room 送达地址；declaredValue 申报物品价值；pickCode 取件码（仅接单后可见）；
 * proofImage 购买凭证必传（防虚报价值）；photo 面单照片、remark 备注可选。
 */
public record OrderCreateDTO(
        String receiver,
        String point,
        String building,
        String room,
        BigDecimal weight,
        BigDecimal declaredValue,
        String pickCode,
        String trackingNo,
        String proofImage,
        String photo,
        String remark
) {
}
