package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.dto.LoginDTO;
import com.campus.express.service.UserService;
import com.campus.express.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 认证接口：@RestController 让返回值自动转 JSON，@RequestMapping 是类级路径前缀。 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    /** POST /api/auth/dev-login：请求体 {"deviceId":"test001"}，返回 token + user */
    @PostMapping("/dev-login")
    public Result<LoginVO> devLogin(@RequestBody LoginDTO dto) {   // 【接收·请求体】JSON：deviceId
        // 边界校验放 Controller：请求是外部输入，必须在这里挡脏数据，Service 只处理已合法的参数
        if (dto == null || dto.deviceId() == null || dto.deviceId().isBlank()) {
            return Result.fail("deviceId 不能为空");
        }
        // trim 去掉前后空格，避免 " test001" 和 "test001" 被当成两个账号
        return Result.ok(userService.devLogin(dto.deviceId().trim()));
    }
}
