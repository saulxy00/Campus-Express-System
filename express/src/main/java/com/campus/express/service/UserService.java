package com.campus.express.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.express.entity.Token;
import com.campus.express.entity.User;
import com.campus.express.mapper.TokenMapper;
import com.campus.express.mapper.UserMapper;
import com.campus.express.vo.LoginVO;
import com.campus.express.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** 用户业务层：登录、资料、实名；Controller 只收请求返结果，判断和拼装放这里方便复用和测试。 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final TokenMapper tokenMapper;

    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    /** 模拟微信登录：本地没有 AppID，就用 deviceId 代替 code，同一个 deviceId 永远对应同一个账号 */
    public LoginVO devLogin(String deviceId) {
        String openid = "dev_" + deviceId;
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getOpenid, openid));
        if (user == null) {
            user = new User();
            user.setOpenid(openid);
            user.setNickname("同学");
            user.setRole(0);              // 0=普通用户（2=管理员，仅测试账号使用）

            user.setBalance(new BigDecimal("100.00")); // 新用户送 100 元体验金，方便演示
            user.setStatus(1);
            user.setVerified(0);          // 新用户未实名
            userMapper.insert(user);      // 自增主键会回填到 user.id
        }
        // 先删掉这个账号的旧票：小程序每次重新编译都会重新登录一次，
        // 不清理的话 t_token 会一行行攒下去；一设备一账号，不会互相踢线
        tokenMapper.delete(new LambdaQueryWrapper<Token>().eq(Token::getUserId, user.getId()));
        String token = UUID.randomUUID().toString().replace("-", "");
        Token record = new Token();
        record.setToken(token);
        record.setUserId(user.getId());
        record.setExpireAt(LocalDateTime.now().plusDays(7));
        tokenMapper.insert(record);
        return new LoginVO(token, toVO(user));
    }


    /** 改资料只开放昵称/头像/手机号；实名信息不接收，否则等于允许顶替别人身份 */
    public UserVO updateProfile(User user, String nickname, String avatar, String phone) {
        user.setNickname(nickname);
        user.setAvatar(avatar == null ? user.getAvatar() : avatar);
        user.setPhone(phone);
        userMapper.updateById(user);
        return toVO(user);
    }

    /**
     * 自助实名（方案 A：填学号 + 姓名，提交即生效，不需要管理员审核）。
     * 学号唯一性先查库给友好提示，并发下由数据库唯一索引兜底（DuplicateKeyException 转成同样提示）。
     */
    public UserVO verify(User user, String realName, String identityNo, String docUrl) {
        User bound = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getIdentityNo, identityNo));
        if (bound != null && !bound.getId().equals(user.getId())) {
            throw new IllegalArgumentException("该学号已被其他账号绑定");
        }
        user.setRealName(realName);
        user.setIdentityNo(identityNo);
        user.setDocUrl(docUrl);      // 可为空：方案 A 不强制上传证件照
        user.setVerified(1);         // 提交即通过
        try {
            userMapper.updateById(user);
        } catch (DuplicateKeyException e) {
            // 并发下唯一索引触发，转成同样的业务提示
            throw new IllegalArgumentException("该学号已被其他账号绑定");
        }
        return toVO(user);
    }

    /** 实体 → VO：余额为空时给 0，避免前端拿到 null 直接报错 */
    public UserVO toVO(User user) {
        return new UserVO(
                user.getId(),
                user.getNickname(),
                user.getAvatar(),
                user.getPhone(),
                user.getIdentityNo(),
                user.getRealName(),
                user.getVerified() != null && user.getVerified() == 1,
                user.getRole(),
                user.getBalance() == null ? BigDecimal.ZERO : user.getBalance());
    }
}
