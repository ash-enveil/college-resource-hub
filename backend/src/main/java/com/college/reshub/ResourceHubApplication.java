package com.college.reshub;

import com.college.reshub.config.AppProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@MapperScan("com.college.reshub.mapper")
@EnableConfigurationProperties(AppProperties.class)
public class ResourceHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResourceHubApplication.class, args);
    }
}
