package com.campus.express.dto;

/** 登录入参：用 record（字段不可变、自动生成构造器），前端 JSON {"deviceId":"test001"} 按字段名自动塞进来。 */
public record LoginDTO(String deviceId) {
}
