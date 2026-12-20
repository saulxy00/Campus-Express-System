package com.campus.express.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.express.common.BizException;
import com.campus.express.entity.User;
import com.campus.express.entity.WalletFlow;
import com.campus.express.mapper.UserMapper;
import com.campus.express.mapper.WalletFlowMapper;
import com.campus.express.vo.WalletVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 钱包业务层：全系统唯一允许改余额的地方，任何业务都不直接 update t_user.balance。
 * 好处是“改余额”和“记流水”永远成对出现，不可能钱变了流水没记；扣钱/加钱都 @Transactional，失败一起回滚。
 */
@Service
@RequiredArgsConstructor
public class WalletService {

    /** 流水最多返回最近 50 条，避免账户用久了列表过长 */
    private static final int FLOW_LIMIT = 50;

    private final UserMapper userMapper;
    private final WalletFlowMapper flowMapper;

    /** 钱包页数据：余额、累计收益、最近流水 */
    public WalletVO wallet(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        List<WalletFlow> flows = flowMapper.selectList(
                new LambdaQueryWrapper<WalletFlow>()
                        .eq(WalletFlow::getUserId, userId)
                        .orderByDesc(WalletFlow::getId)
                        .last("LIMIT " + FLOW_LIMIT));
        List<WalletVO.Flow> list = flows.stream()
                .map(f -> new WalletVO.Flow(f.getId(), f.getType(), f.getAmount(), f.getBalanceAfter(),
                        f.getOrderNo(), f.getRemark(), f.getCreateTime()))
                .toList();
        BigDecimal totalIncome = flowMapper.sumIncome(userId);
        return new WalletVO(user.getBalance(), totalIncome == null ? BigDecimal.ZERO : totalIncome, list);
    }

    /**
     * 托管：发布订单时先把代取费从发布者余额扣下放在平台，确认送达才结算。
     * 保护双方 —— 发布者不怕跑单，代取员不怕白干。
     */
    @Transactional(rollbackFor = Exception.class)
    public void escrow(Long userId, BigDecimal amount, String orderNo) {
        deduct(userId, amount, "escrow", orderNo, "订单 " + orderNo + " 代取费托管");
    }

    /** 退款：取消订单时把托管的代取费退回发布者 */
    @Transactional(rollbackFor = Exception.class)
    public void refund(Long userId, BigDecimal amount, String orderNo, String remark) {
        add(userId, amount, "refund", orderNo, remark);
    }

    /** 收益：发布者确认送达后，托管的代取费结算给代取员 */
    @Transactional(rollbackFor = Exception.class)
    public void income(Long userId, BigDecimal amount, String orderNo) {
        add(userId, amount, "income", orderNo, "订单 " + orderNo + " 代取收益");
    }

    /** 充值（演示用，不对接微信支付） */
    @Transactional(rollbackFor = Exception.class)
    public void recharge(Long userId, BigDecimal amount) {
        add(userId, amount, "recharge", null, "余额充值");
    }

    /** 提现（演示用，直接减余额） */
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long userId, BigDecimal amount) {
        deduct(userId, amount, "withdraw", null, "提现到微信零钱（演示）");
    }

    /** 统一的“加钱”入口：先 normalize 金额（>0、两位小数），再加余额并记流水 */
    private void add(Long userId, BigDecimal amount, String type, String orderNo, String remark) {
        BigDecimal money = normalize(amount);
        userMapper.addBalance(userId, money);
        writeFlow(userId, type, money, orderNo, remark);
    }

    /**
     * 统一的“扣钱”入口：deductBalance 的 WHERE balance >= amount 由数据库保证不出现负余额。
     * 影响 0 行即余额不够，转成业务提示并随事务回滚。
     */
    private void deduct(Long userId, BigDecimal amount, String type, String orderNo, String remark) {
        BigDecimal money = normalize(amount);
        int rows = userMapper.deductBalance(userId, money);
        if (rows == 0) {
            throw new BizException("余额不足，请先充值");
        }
        writeFlow(userId, type, money.negate(), orderNo, remark);
    }

    /** 写一条流水：金额带符号，并记录操作后的余额快照（同一事务里重新查一次拿最新值） */
    private void writeFlow(Long userId, String type, BigDecimal delta, String orderNo, String remark) {
        User user = userMapper.selectById(userId);
        WalletFlow flow = new WalletFlow();
        flow.setUserId(userId);
        flow.setType(type);
        flow.setAmount(delta);
        flow.setBalanceAfter(user.getBalance());
        flow.setOrderNo(orderNo);
        flow.setRemark(remark);
        flow.setCreateTime(LocalDateTime.now());
        flowMapper.insert(flow);
    }

    private BigDecimal normalize(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BizException("金额必须大于 0");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
