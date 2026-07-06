package com.likecommunity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 社区团购生活服务平台
 * 技术栈: Spring Boot 3 + MyBatis-Plus + Redis + MySQL
 *
 * @author like-community
 */
@EnableAsync
@EnableScheduling
@SpringBootApplication
public class LikeCommunityApplication {

    public static void main(String[] args) {
        SpringApplication.run(LikeCommunityApplication.class, args);
    }
}
