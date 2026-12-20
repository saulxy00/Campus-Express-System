package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 用户数据访问层：继承 BaseMapper<User> 即可获得单表 CRUD，方法体一行不用写。
 * 下面两个 @Update 是跟钱有关的原子操作，故意不用“查出来 + 改 + 存回去”，
 * 因为并发下会丢更新；交给数据库做 balance = balance - ?，返回 0 行就说明余额不够。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /** 扣款：余额不足时影响 0 行，调用方据此抛“余额不足” */
    @Update("UPDATE t_user SET balance = balance - #{amount} WHERE id = #{id} AND balance >= #{amount}")
    int deductBalance(@Param("id") Long id, @Param("amount") BigDecimal amount);

    /** 加钱：退款、收益、充值、赔付都用它 */
    @Update("UPDATE t_user SET balance = balance + #{amount} WHERE id = #{id}")
    int addBalance(@Param("id") Long id, @Param("amount") BigDecimal amount);}
