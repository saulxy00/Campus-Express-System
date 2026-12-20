package com.campus.express.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户实体：字段按“驼峰 ↔ 下划线”自动对应（identityNo ↔ identity_no）。
 * 余额故意放用户表而不是单独的钱包表：一个用户一个钱包，拆表只会多一次 join 还容易两边对不上，
 * 变动明细另存 t_wallet_flow，做到“当前值 + 流水”两者都有。
 */
@Data                       // Lombok：自动生成 getter/setter/toString
@TableName("t_user")        // 表名
public class User {

    @TableId(type = IdType.AUTO)   // 主键，数据库自增，插入时不用自己填
    private Long id;
    private String openid;         // 登录身份标识：本地用 "dev_"+deviceId 模拟微信 openid
    private String nickname;       // 昵称，“我的”页面显示
    private String avatar;         // 头像 URL
    private String phone;          // 手机号，出库后对交易对方可见
    private String realName;       // 实名姓名
    private String identityNo;     // 学号/工号：学生填学号，教师填工号
    private String docUrl;         // 学生证/教师证/工作证照片的 URL
    private Integer verified;      // 0=未实名 1=已实名；未实名不能发单、接单
    private Integer role;          // 角色：本项目只有用户一种，统一为 0
    private BigDecimal balance;    // 账户余额（元），发布订单时先托管扣除
    private Integer status;        // 账号状态：1=正常 0=禁用
    private LocalDateTime createTime; // 注册时间，库里有默认值，代码里一般不用 set
}
