package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.service.MessageService;
import com.campus.express.vo.MessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 站内消息接口：消息只由后端在订单节点产生，写操作只有“标记已读”，且都限定在本人。 */
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    /** GET /api/messages 最近 50 条，新的在前 */
    @GetMapping
    public Result<List<MessageVO>> list() {
        return Result.ok(messageService.list(UserContext.get()));
    }

    /** GET /api/messages/unread-count 首页/我的页面显示红点数字 */
    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(messageService.unreadCount(UserContext.get()));
    }

    /** POST /api/messages/{id}/read 单条已读 */
    @PostMapping("/{id}/read")
    public Result<Void> read(@PathVariable Long id) {   // 【接收·路径】{id} 消息 id
        messageService.markRead(UserContext.get(), id);
        return Result.ok(null);
    }
}
