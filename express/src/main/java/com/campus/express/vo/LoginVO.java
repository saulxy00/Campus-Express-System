package com.campus.express.vo;

/** 登录返回体一次给两样：token 供后续请求证明“我是谁”，user 让前端直接渲染“我的”页面而不用再发一次请求。 */
public record LoginVO(String token, UserVO user) {
}
