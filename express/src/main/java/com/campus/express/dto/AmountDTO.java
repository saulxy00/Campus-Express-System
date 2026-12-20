package com.campus.express.dto;

import java.math.BigDecimal;

/** 充值 / 提现入参，只有一个金额（演示用，不对接真实支付）。 */
public record AmountDTO(BigDecimal amount) {
}
