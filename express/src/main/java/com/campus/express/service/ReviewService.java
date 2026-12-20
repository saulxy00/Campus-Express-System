package com.campus.express.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.express.common.BizException;
import com.campus.express.dto.ReviewCreateDTO;
import com.campus.express.entity.Order;
import com.campus.express.entity.Review;
import com.campus.express.entity.User;
import com.campus.express.mapper.OrderMapper;
import com.campus.express.mapper.ReviewMapper;
import com.campus.express.mapper.UserMapper;
import com.campus.express.vo.ReviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 评价业务层：双向评价，一单双方各一次（发布者评代取员 / 代取员评发布者）。
 * 三条“不能评”：订单须已完成、须是参与者、一人一单只能评一次（先查给提示，唯一索引兜底并发）。
 * 评价人/被评价人由订单关系推导，前端传不了 target，防止伪造“被评价人”。
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;
    private final MessageService messageService;

    /** 创建评价：规则见类注释；target 与 role 全部按订单关系推导，不从前端取 */
    @Transactional(rollbackFor = Exception.class)
    public ReviewVO create(Long userId, ReviewCreateDTO dto) {
        Order order = orderMapper.selectById(dto.orderNo());
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (!OrderService.FINISHED.equals(order.getStatus())) {
            throw new BizException("订单完成后才能评价");
        }
        boolean isPublisher = order.getPublisherId().equals(userId);
        boolean isCourier = order.getCourierId() != null && order.getCourierId().equals(userId);
        if (!isPublisher && !isCourier) {
            throw new BizException("你不是这笔订单的参与人");
        }
        Long targetId = isPublisher ? order.getCourierId() : order.getPublisherId();
        String role = isPublisher ? "publisher" : "courier";
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderNo, dto.orderNo())
                .eq(Review::getRaterId, userId));
        if (exists != null && exists > 0) {
            throw new BizException("你已经评价过这笔订单");
        }
        Review review = new Review();
        review.setOrderNo(dto.orderNo());
        review.setRaterId(userId);
        review.setTargetId(targetId);
        review.setRole(role);
        review.setStars(dto.stars());
        review.setContent(dto.content());
        review.setCreateTime(LocalDateTime.now());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            // 并发下两次提交同时通过了上面的检查，由唯一索引兜底
            throw new BizException("你已经评价过这笔订单");
        }
        messageService.send(targetId, "收到新评价",
                "订单 " + dto.orderNo() + " 收到 " + dto.stars() + " 星评价",
                "REVIEW", dto.orderNo());
        // 返回体里补上双方昵称：前端提交完可以直接展示，不用再查一次评价列表
        return toVO(review, userMapper.selectById(userId), userMapper.selectById(targetId));
    }


    private ReviewVO toVO(Review r, User rater, User target) {
        return new ReviewVO(r.getId(), r.getOrderNo(), r.getRaterId(),
                rater == null ? null : rater.getNickname(),
                r.getTargetId(), target == null ? null : target.getNickname(),
                r.getRole(), r.getStars(), r.getContent(), r.getCreateTime());
    }
}
