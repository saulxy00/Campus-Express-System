package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.dto.ReviewCreateDTO;
import com.campus.express.service.ReviewService;
import com.campus.express.vo.ReviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 评价接口：评价人身份由后端按订单关系判断，前端只给订单号、几星和文字。 */
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /** POST /api/reviews：请求体 {"orderNo":"KD...","stars":5,"content":"谢谢"} */
    @PostMapping
    public Result<ReviewVO> create(@RequestBody ReviewCreateDTO dto) {   // 【接收·请求体】JSON：orderNo / stars / content
        if (dto == null || dto.orderNo() == null || dto.orderNo().isBlank()) {
            return Result.fail("订单号不能为空");
        }
        if (dto.stars() == null || dto.stars() < 1 || dto.stars() > 5) {
            return Result.fail("请选择 1-5 星");
        }
        String content = dto.content() == null ? "" : dto.content().trim();
        if (content.length() > 100) {
            return Result.fail("评价内容不能超过 100 字");
        }
        ReviewCreateDTO clean = new ReviewCreateDTO(dto.orderNo().trim(), dto.stars(),
                content.isEmpty() ? null : content);
        return Result.ok(reviewService.create(UserContext.get(), clean));
    }

}
