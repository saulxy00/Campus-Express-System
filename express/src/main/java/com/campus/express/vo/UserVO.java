package com.campus.express.vo;

import java.math.BigDecimal;

/**
 * 返回给前端的用户信息：实体里的 openid、status 不暴露，verified 由 tinyint(0/1) 转成 true/false。
 * balance 一起返回，是因为发布页要显示“余额够不够付这单”，单独再调钱包接口会让页面闪一下。
 */
public record UserVO(
        Long id,
        String nickname,
        String avatar,
        String phone,
        String identityNo,   // 学号/工号，前端自己决定要不要打码显示
        String realName,
        boolean verified,    // 转成布尔值，前端 wx:if="{{verified}}" 直接用
        Integer role,        // 统一 0；保留字段位，前端不用它区分入口
        BigDecimal balance
) {
}
