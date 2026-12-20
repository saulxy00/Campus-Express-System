package com.campus.express.common;

/**
 * 当前登录用户上下文：Tomcat 一个请求一个线程，拦截器 set(userId)，Controller/Service 在同线程 get()，
 * 这样不用把 userId 一层层当参数往下传。
 * 必须 clear()：线程是复用的，不清的话下一个请求可能拿到上一个用户的 id（串号），属于严重 bug。
 */
public class UserContext {
    private static final ThreadLocal<Long> CURRENT_USER_ID = new ThreadLocal<>();
    public static void set(Long userId) {
        CURRENT_USER_ID.set(userId);
    }
    public static Long get() {
        return CURRENT_USER_ID.get();
    }
    public static void clear() {
        CURRENT_USER_ID.remove();   // 用 remove 而不是 set(null)，才能真正释放
    }
}
