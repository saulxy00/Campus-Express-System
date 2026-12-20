package com.campus.express.config;

import com.campus.express.interceptor.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;


/**
 * 把拦截器注册进 Spring MVC，并决定“哪些路径要验票、哪些不要”（implements WebMvcConfigurer 是 Spring 的扩展点）。
 * 同时把 /files/** 映射到磁盘目录，上传接口返回的路径才能被小程序直接访问；addResourceLocations 必须以 / 结尾，否则图片 404。
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/**",   // 登录接口本身，没登录当然不能要求带票
                        "/error"          // Spring Boot 错误处理路径，不放过会覆盖真实错误
                );
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 与 UploadController 共用“启动目录/uploads”，换机器不用改路径
        String dir = Paths.get(System.getProperty("user.dir"), "uploads").toString().replace('\\', '/');
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + dir + "/");
    }
}
