package com.campus.express.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/** 消息返回体：readFlag(0/1) 转成 boolean，前端 wx:if="{{!item.read}}" 直接标红点。 */
public record MessageVO(
        Long id,
        String title,
        String content,
        String type,
        String orderNo,
        boolean read,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime createTime
) {
}
