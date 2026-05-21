package com.myapp.governmentwritting;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@EnableKnife4j
public class GovernmentWrittingApplication {


    public static void main(String[] args) {
        SpringApplication.run(GovernmentWrittingApplication.class, args);
    }

}
