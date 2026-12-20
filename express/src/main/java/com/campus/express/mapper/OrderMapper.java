package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.Order;
import org.apache.ibatis.annotations.Mapper;

/** 订单数据访问层：单表增删改查全部由 BaseMapper 提供；抢单的防并发 SQL 在 OrderService#accept 里用条件更新完成。 */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
