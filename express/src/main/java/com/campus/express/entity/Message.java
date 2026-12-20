package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息：订单每个关键节点由后端自动写一条，双方都能在“消息”页看到进展。
 * 用服务端写消息而不是只靠前端轮询：用户退出后再回来仍能看到错过了什么，接微信订阅消息也只需在 send 里多推一次。
 */
@Data
@TableName("t_message")
public class Message {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;     // 收件人
    private String title;
    private String content;
    private String type;     // SYSTEM / ORDER / WALLET / REVIEW
    private String orderNo;
    private Integer readFlag; // 0 未读 1 已读（字段名避开 SQL 关键字 read）
    private LocalDateTime createTime;
}
