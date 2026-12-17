package com.trademall.common.web.config;

import com.trademall.common.web.GlobalExceptionHandler;
import com.trademall.common.web.TraceIdFilter;
import com.trademall.common.web.UserContextInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 公共组件自动装配：traceId 过滤器、用户上下文拦截器、全局异常处理、CORS。
 * 各服务基础包不同，公共组件统一经 @Import 注册（不做全项目包扫描）。
 */
@AutoConfiguration
@Import({TraceIdFilter.class, GlobalExceptionHandler.class})
public class WebCommonAutoConfiguration {

    @Bean
    public UserContextInterceptor userContextInterceptor() {
        return new UserContextInterceptor();
    }

    @Bean
    public WebMvcConfigurer userContextWebMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(userContextInterceptor()).addPathPatterns("/**");
            }

            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOriginPatterns("*")
                        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                        .allowedHeaders("*")
                        .allowCredentials(true)
                        .maxAge(3600);
            }
        };
    }
}
