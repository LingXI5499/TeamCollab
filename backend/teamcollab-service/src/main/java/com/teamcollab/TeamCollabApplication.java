package com.teamcollab;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// 应用启动类：单体应用入口，扫描业务模块与横切包
@SpringBootApplication
@MapperScan("com.teamcollab.**.mapper")
public class TeamCollabApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamCollabApplication.class, args);
    }
}
