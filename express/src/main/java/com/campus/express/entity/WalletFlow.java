package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包流水：每笔余额变动留一条，只新增、不修改、不删除 —— 余额只说明“现在有多少”，流水才能说清“钱是怎么没的”。
 * type：escrow 托管 / refund 退款 / income 收益 / recharge 充值 / withdraw 提现。
 * amount 带符号（收入正、支出负）；balanceAfter 记操作后的余额快照，对账时不用重新累加。
 */
@Data
@TableName("t_wallet_flow")
public class WalletFlow {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String orderNo;
    private String remark;
    private LocalDateTime createTime;
}
