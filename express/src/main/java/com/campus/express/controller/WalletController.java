package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.dto.AmountDTO;
import com.campus.express.service.WalletService;
import com.campus.express.vo.WalletVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 钱包接口：查余额流水、演示充值、演示提现。
 * 故意没有“转账”：钱只在订单流程里由 WalletService 流动，前端没有直接加钱/转钱的入口，这是防刷钱的核心设计。
 */
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");
    private static final BigDecimal MAX_RECHARGE = new BigDecimal("1000");
    private static final BigDecimal MAX_WITHDRAW = new BigDecimal("2000");

    private final WalletService walletService;

    /** GET /api/wallet 余额 + 累计收益 + 最近 50 条流水 */
    @GetMapping
    public Result<WalletVO> wallet() {
        return Result.ok(walletService.wallet(UserContext.get()));
    }

    /** POST /api/wallet/recharge 演示充值，不对接真实支付 */
    @PostMapping("/recharge")
    public Result<WalletVO> recharge(@RequestBody AmountDTO dto) {   // 【接收·请求体】JSON：amount
        BigDecimal amount = dto == null ? null : dto.amount();
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0) {
            return Result.fail("充值金额至少 0.01 元");
        }
        if (amount.compareTo(MAX_RECHARGE) > 0) {
            return Result.fail("单次充值不能超过 1000 元");
        }
        Long userId = UserContext.get();
        walletService.recharge(userId, amount);
        return Result.ok(walletService.wallet(userId));
    }

    /** POST /api/wallet/withdraw 演示提现 */
    @PostMapping("/withdraw")
    public Result<WalletVO> withdraw(@RequestBody AmountDTO dto) {   // 【接收·请求体】JSON：amount
        BigDecimal amount = dto == null ? null : dto.amount();
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0) {
            return Result.fail("提现金额至少 0.01 元");
        }
        if (amount.compareTo(MAX_WITHDRAW) > 0) {
            return Result.fail("单次提现不能超过 2000 元");
        }
        Long userId = UserContext.get();
        walletService.withdraw(userId, amount);
        return Result.ok(walletService.wallet(userId));
    }
}
