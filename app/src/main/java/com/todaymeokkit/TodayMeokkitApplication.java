package com.todaymeokkit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling // 단계 기한 1초 스케줄러용 (명세 §7)
public class TodayMeokkitApplication {
    public static void main(String[] args) {
        SpringApplication.run(TodayMeokkitApplication.class, args);
    }
}
