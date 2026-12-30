package com.chengyi;

// 导入 Spring Boot 启动所需的注解与核心类
import com.chengyi.config.DotEnvLoader;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ChengyiApplication —— 承艺后端应用启动类
 * 作用：作为 Spring Boot 应用入口，启动内嵌 Tomcat 并装配全部 Bean
 * 说明：@SpringBootApplication 组合了配置类、组件扫描与自动配置；
 *      @MapperScan 扫描 MyBatis-Plus 的 Mapper 接口，使其生成代理实现。
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.chengyi.mapper")
public class ChengyiApplication {

    // main 方法：JVM 入口，先加载本地 .env，再通过 SpringApplication.run 启动应用
    public static void main(String[] args) {
        DotEnvLoader.load();
        SpringApplication.run(ChengyiApplication.class, args);
    }
}
