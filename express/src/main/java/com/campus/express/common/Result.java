package com.campus.express.common;

/**
 * 统一返回体 {code, msg, data}：前端只写一次解析逻辑。
 * code 0=成功、非 0=失败（以后可细分 401/403 让前端跳不同页面）；泛型 data 可装对象、列表或空，不必为每种返回建类。
 */
public record Result<T>(Integer code, String msg, T data) {

    /** 成功：code 固定 0，业务数据放进 data */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "success", data);
    }

    /** 失败：code=500，data 为空，msg 说明原因 */
    public static <T> Result<T> fail(String msg) {
        return new Result<>(500, msg, null);
    }
}
