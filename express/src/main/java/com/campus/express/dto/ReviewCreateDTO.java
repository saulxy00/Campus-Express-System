package com.campus.express.dto;

/** 评价入参：只收星星和文字；评价人/被评价人不从这里传，全部按订单关系推导。 */
public record ReviewCreateDTO(String orderNo, Integer stars, String content) {
}
