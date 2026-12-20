package com.campus.express.dto;

/** 实名认证入参（方案 A：自助提交，无需审核）。realName/identityNo 必填，docUrl 可选且只能是本站 /files/ 路径。 */
public record VerifyDTO(String realName, String identityNo, String docUrl) {
}
