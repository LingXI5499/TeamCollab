package com.teamtask;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@MapperScan("com.teamtask.mapper")
@SpringBootApplication
public class TeamTaskApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamTaskApplication.class, args);
    }
}
