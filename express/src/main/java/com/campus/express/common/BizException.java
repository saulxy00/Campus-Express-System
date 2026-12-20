package com.campus.express.common;

/**
 * 业务异常：表达“用户看得懂、且能靠操作避免”的错误，例如余额不足、订单被抢走、未实名不能接单。
 * 单独造异常而不直接 return Result.fail：Service 不关心 HTTP 格式，抛异常还能让 @Transactional 自动回滚，
 * 最后由 GlobalExceptionHandler 统一转成 Result，几十个接口只有一套错误出口。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
