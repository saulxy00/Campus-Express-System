package com.campus.express.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/** 评价返回体：比实体多了两个“名字”字段，前端不用再按 id 查人。 */
public record ReviewVO(
        Long id,
        String orderNo,
        Long raterId,
        String raterName,
        Long targetId,
        String targetName,
        String role,
        Integer stars,
        String content,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime createTime
) {
}
