package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.Message;
import org.apache.ibatis.annotations.Mapper;

/** 站内消息数据访问层：列表、未读数、已读标记都用 BaseMapper + 条件构造器完成。 */
@Mapper
public interface MessageMapper extends BaseMapper<Message> {
}
