package com.campus.express.dto;

/** 修改资料入参：只开放昵称、头像、手机号；实名信息走 /api/me/verify 且只允许提交一次。 */
public record ProfileDTO(String nickname, String avatar, String phone) {
}
