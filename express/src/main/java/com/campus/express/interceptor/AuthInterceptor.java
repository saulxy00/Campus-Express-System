package com.campus.express.interceptor;

import com.campus.express.common.Result;
import com.campus.express.common.UserContext;
import com.campus.express.entity.Token;
import com.campus.express.mapper.TokenMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;

/**
 * 登录拦截器：所有要登录的接口的第一道关，只写一遍就几十个接口生效，业务代码只关心“我是谁”。
 * 选拦截器而非 Filter：拦截器在 Spring MVC 层、能拿到 handler，更适合做登录校验这类业务相关的事。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenMapper tokenMapper;

    // Spring Boot 启动时自动创建好这个 Bean，专门用来把对象转成 JSON 字符串
    private final ObjectMapper objectMapper;

    /** Controller 执行前调用：返回 true 放行，返回 false 请求到此为止 */
    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        // 1. 浏览器的跨域预检请求不带头、也不该被拦，直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        // 2. 从请求头取票，约定 Authorization: Bearer xxx；也兼容直接写 xxx，方便 Postman 调试
        String token = request.getHeader("Authorization");   // 【接收·请求头】全站唯一从前端取身份的地方
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);   // 去掉 "Bearer " 这 7 个字符
        }
        if (token == null || token.isBlank()) {
            writeError(response, "未登录，请先登录");
            return false;
        }
        // 3. 查票：token 就是 t_token 的主键，所以直接用 selectById
        Token record = tokenMapper.selectById(token);
        if (record == null) {
            writeError(response, "登录已失效，请重新登录");
            return false;
        }
        // 4. 验有效期：过期时间早于现在 = 过期
        if (record.getExpireAt().isBefore(LocalDateTime.now())) {
            tokenMapper.deleteById(token);   // 顺手把过期记录删掉，别让它越攒越多
            writeError(response, "登录已过期，请重新登录");
            return false;
        }
        // 5. 验票通过：userId 来自数据库而不是前端传的，所以伪造不了
        UserContext.set(record.getUserId());
        return true;
    }

    /** 请求彻底结束后调用（不管成功还是抛异常）：必须清空 ThreadLocal，理由见 UserContext 的注释 */
    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception ex) {
        UserContext.clear();
    }

    /** 统一输出 401：不用 Result.fail（它固定 code=500），前端要区分“没登录”和“服务器出错” */
    private void writeError(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(401);                                  // HTTP 状态码
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(new Result<>(401, msg, null)));
    }
}
