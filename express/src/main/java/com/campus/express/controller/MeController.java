package com.campus.express.controller;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.dto.ProfileDTO;
import com.campus.express.dto.VerifyDTO;
import com.campus.express.entity.User;
import com.campus.express.service.UserService;
import com.campus.express.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 当前登录用户自己的信息：路径故意不带 id，因为“我是谁”由 token 决定，前端没机会传别人的 id。 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MeController {

    private final UserService userService;

    /** GET /api/me，请求头必须带 Authorization: Bearer <token> */
    @GetMapping("/me")
    public Result<UserVO> me() {
        Long userId = UserContext.get();
        User user = userService.getById(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        return Result.ok(userService.toVO(user));
    }

    /** PUT /api/me 改昵称/头像/手机号：手机号是交易必需信息所以校验格式，留空表示“不改”而不是清空 */
    @PutMapping("/me")
    public Result<UserVO> update(@RequestBody ProfileDTO dto) {   // 【接收·请求体】JSON：nickname / avatar / phone
        User user = userService.getById(UserContext.get());
        if (user == null) {
            return Result.fail("用户不存在");
        }
        if (dto == null) {
            return Result.fail("参数不能为空");
        }
        String nickname = dto.nickname() == null ? "" : dto.nickname().trim();
        String avatar = dto.avatar() == null ? "" : dto.avatar().trim();
        String phone = dto.phone() == null ? "" : dto.phone().trim();
        if (nickname.isEmpty() || nickname.length() > 20) {
            return Result.fail("昵称不能为空，且不超过 20 字");
        }
        if (!avatar.isEmpty() && !avatar.startsWith("/files/") && !avatar.startsWith("http")) {
            return Result.fail("头像路径不合法");
        }
        // 留空表示不修改；填了就必须是 11 位手机号
        if (!phone.isEmpty() && !phone.matches("^1[3-9]\\d{9}$")) {
            return Result.fail("请填写正确的 11 位手机号");
        }
        return Result.ok(userService.updateProfile(user, nickname,
                avatar.isEmpty() ? null : avatar,
                phone.isEmpty() ? null : phone));
    }

    /** POST /api/me/verify 自助实名：这里只校验格式和必填，学号唯一性在 Service 里查库判断 */
    @PostMapping("/me/verify")
    public Result<UserVO> verify(@RequestBody VerifyDTO dto) {   // 【接收·请求体】JSON：realName / identityNo / docUrl
        Long userId = UserContext.get();
        User user = userService.getById(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        // 已实名不能再改：允许随意改实名，等于允许顶替别人身份
        if (Integer.valueOf(1).equals(user.getVerified())) {
            return Result.fail("已完成实名认证，无需重复提交");
        }
        String realName = dto.realName() == null ? "" : dto.realName().trim();
        String identityNo = dto.identityNo() == null ? "" : dto.identityNo().trim();
        String docUrl = dto.docUrl() == null ? "" : dto.docUrl().trim();
        if (realName.isEmpty()) {
            return Result.fail("请填写真实姓名");
        }
        if (realName.length() > 20) {
            return Result.fail("姓名过长");
        }
        // 学号/工号统一按纯数字 6-20 位校验
        if (!identityNo.matches("\\d{6,20}")) {
            return Result.fail("学号/工号应为 6-20 位数字");
        }
        // 照片是可选项；一旦传了，必须是本站上传接口给出的路径
        if (!docUrl.isEmpty() && !docUrl.startsWith("/files/")) {
            return Result.fail("证件照路径不合法");
        }
        try {
            return Result.ok(userService.verify(user, realName, identityNo, docUrl));
        } catch (IllegalArgumentException e) {
            // 业务规则不通过（如学号被占用），按普通失败返回，不抛 500
            return Result.fail(e.getMessage());
        }
    }

}
