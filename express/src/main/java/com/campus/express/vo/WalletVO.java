package com.campus.express.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 钱包页：余额 + 累计代取收益 + 最近流水，一个接口一次返回（流水只有钱包页用，直接内嵌，省一个顶层类）。 */
public record WalletVO(BigDecimal balance, BigDecimal totalIncome, List<Flow> flows) {

    /** 一条流水：amount 带符号，正数收入、负数支出 */
    public record Flow(
            Long id,
            String type,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String orderNo,
            String remark,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime createTime
    ) {
    }
}
