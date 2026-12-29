package com.chengyi.config;

import com.chengyi.security.JwtInterceptor;
import com.chengyi.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

/**
 * WebMvcConfig —— MVC 扩展配置
 * 作用：注册 JWT 拦截器、放开接口文档与错误页、配置开发期跨域、映射课程视频静态目录
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtUtil jwtUtil;
    private final String storageDir;

    public WebMvcConfig(JwtUtil jwtUtil,
                        @Value("${app.storage.dir:./data/uploads}") String storageDir) {
        this.jwtUtil = jwtUtil;
        this.storageDir = storageDir;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new JwtInterceptor(jwtUtil))
                .addPathPatterns("/**")
                // 接口文档与静态资源不参与鉴权
                .excludePathPatterns(
                        "/doc.html",
                        "/webjars/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-resources/**",
                        "/favicon.ico",
                        "/error",
                        // 课程视频为公开教学素材，允许匿名访问
                        "/media/**"
                );
    }

    /**
     * 课程演示视频：把本地 storage 下的 videos 目录映射为 /media/videos/** 公开资源。
     * Spring 的静态资源处理器原生支持 Range 请求，视频可以随意拖拽进度条。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path videoDir = Paths.get(storageDir, "videos").toAbsolutePath().normalize();
        String location = videoDir.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/media/videos/**")
                .addResourceLocations(location)
                .setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic());
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 前端开发服务器独立端口，仅放行本地来源
        registry.addMapping("/**")
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
