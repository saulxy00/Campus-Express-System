package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价实体：一单双方各评一次（发布者评代取员、代取员评发布者）。
 * 防重复不靠“先查再插”（并发下都会查到没评过），真正兜底是唯一索引 uk_order_rater，查一次只为给友好提示。
 */
@Data
@TableName("t_review")
public class Review {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;
    private Long raterId;    // 评价人
    private Long targetId;   // 被评价人

    /** publisher=发布者评代取员；courier=代取员评发布者 */
    private String role;

    private Integer stars;   // 1-5
    private String content;
    private LocalDateTime createTime;
}
