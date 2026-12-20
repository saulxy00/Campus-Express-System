package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.Review;
import org.apache.ibatis.annotations.Mapper;

/** 评价数据访问层：唯一索引 uk_order_rater 保证一单一人只能评一次，并发重复插入的异常由 Service 兜底。 */
@Mapper
public interface ReviewMapper extends BaseMapper<Review> {
}
