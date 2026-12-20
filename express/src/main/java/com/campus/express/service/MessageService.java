package com.campus.express.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.express.entity.Message;
import com.campus.express.mapper.MessageMapper;
import com.campus.express.vo.MessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内消息业务层：订单节点调 send 写消息、本人查列表/未读数、点开后标记已读。
 * 消息是系统事件通知而非聊天，没有会话概念，一条消息只属于一个收件人。
 */
@Service
@RequiredArgsConstructor
public class MessageService {

    private static final int LIST_LIMIT = 50;

    private final MessageMapper messageMapper;

    /** 写一条消息：订单所有关键节点都调用它，与主流程同一事务，写失败一起回滚 */
    public void send(Long userId, String title, String content, String type, String orderNo) {
        Message message = new Message();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setOrderNo(orderNo);
        message.setReadFlag(0);
        message.setCreateTime(LocalDateTime.now());
        messageMapper.insert(message);
    }

    public List<MessageVO> list(Long userId) {
        List<Message> list = messageMapper.selectList(
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getUserId, userId)
                        .orderByDesc(Message::getId)
                        .last("LIMIT " + LIST_LIMIT));
        return list.stream()
                .map(m -> new MessageVO(m.getId(), m.getTitle(), m.getContent(), m.getType(),
                        m.getOrderNo(), m.getReadFlag() != null && m.getReadFlag() == 1, m.getCreateTime()))
                .toList();
    }

    public long unreadCount(Long userId) {
        return messageMapper.selectCount(
                new LambdaQueryWrapper<Message>()
                        .eq(Message::getUserId, userId)
                        .eq(Message::getReadFlag, 0));
    }

    /** 标记单条已读：WHERE 带 user_id，否则改个 id 就能把别人的消息标成已读 */
    public void markRead(Long userId, Long id) {
        messageMapper.update(null,
                new LambdaUpdateWrapper<Message>()
                        .eq(Message::getId, id)
                        .eq(Message::getUserId, userId)
                        .set(Message::getReadFlag, 1));
    }}
