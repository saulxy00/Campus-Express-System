package com.campus.express;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 项目启动入口：run 之后创建 Spring 容器、启动内置 Tomcat（8080），并扫描本包及子包的组件。
 * @SpringBootApplication = 配置类 + 按依赖自动装配 + 组件扫描，所以 controller/service/mapper 必须放在 com.campus.express 下。
 */
@SpringBootApplication
public class ExpressApplication {

    public static void main(String[] args) {
        // run 之后进程一直挂着，直到手动停止
        SpringApplication.run(ExpressApplication.class, args);
    }

}
