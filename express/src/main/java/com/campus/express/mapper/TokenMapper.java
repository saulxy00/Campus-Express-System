package com.campus.express.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.express.entity.Token;
import org.apache.ibatis.annotations.Mapper;

/** Token 数据访问层：不写任何方法，insert / selectById / deleteById 等单表 CRUD 都由 BaseMapper 提供。 */
@Mapper
public interface TokenMapper extends BaseMapper<Token> {
}
