package com.namnn.myrealtimechat;

import com.namnn.myrealtimechat.config.ChatProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(ChatProperties.class)
public class MyRealTimeChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(MyRealTimeChatApplication.class, args);
    }

}
