package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.WalletFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/** 钱包流水数据访问层：除通用 CRUD 外只多一个 SUM 聚合（BaseMapper 不提供，所以用 @Select 直接写 SQL）。 */
@Mapper
public interface WalletFlowMapper extends BaseMapper<WalletFlow> {

    /** 累计收益：只统计 type='income'；COALESCE 让“一条收益都没有”时返回 0 而不是 null */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM t_wallet_flow WHERE user_id = #{userId} AND type = 'income'")
    BigDecimal sumIncome(@Param("userId") Long userId);
}
