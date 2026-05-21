package com.myapp.governmentwritting.config;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import springfox.documentation.builders.ApiInfoBuilder;
import springfox.documentation.builders.PathSelectors;
import springfox.documentation.builders.RequestHandlerSelectors;
import springfox.documentation.service.ApiInfo;
import springfox.documentation.service.Contact;
import springfox.documentation.spi.DocumentationType;
import springfox.documentation.spring.web.plugins.Docket;

/**
 * @description: 升级版石景山政务公文接口文档配置（完美兼容微服务网关体系）
 * @author: 李昊
 * @date: 2026-05-20
 * @version: 2.0
 */
@Configuration
@EnableKnife4j // 关键：只需保留这一个核心增强注解即可，它会自动激活底层的 Swagger 组件
public class SwaggerConfig {

    @Bean
    public Docket createRestApi() {
        // 关键调整：使用基准的 DocumentationType.SWAGGER_2 规范
        return new Docket(DocumentationType.SWAGGER_2)
                .apiInfo(apiInfo())
                .select()
                // 精确扫描你搬家后真实的 controls 物理包路径
                .apis(RequestHandlerSelectors.basePackage("com.myapp.governmentwritting.controller"))
                .paths(PathSelectors.any())
                .build();
    }

    private ApiInfo apiInfo() {
        return new ApiInfoBuilder()
                .title("石景山政务公文系统 - 微服务接口文档")
                .description("依托 Spring Cloud Alibaba 构建的后端分布式服务接口定义")
                .contact(new Contact("Li Hao", "", ""))
                .version("2.0")
                .build();
    }
}