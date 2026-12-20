package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 登录凭证：一行 = 一次登录。用表存 token 而不是 JWT —— 删行即可主动失效，也不用引入额外依赖。 */
@Data
@TableName("t_token")
public class Token {

    /** 主键就是 token 本身：IdType.INPUT 表示由代码传入，UUID 字符串无法自增 */
    @TableId(type = IdType.INPUT)
    private String token;

    private Long userId;              // 这张 token 属于哪个用户
    private LocalDateTime expireAt;   // 过期时间，拦截器里拿它和当前时间比
    private LocalDateTime createdTime;// 创建时间，表里有默认值，插入时不传也能自动填
}
