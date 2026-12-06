package com.teamcollab;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

// 应用启动类：单体应用入口，扫描业务模块与横切包
@SpringBootApplication
// Mapper 使用全限定 Bean 名，避免不同模块下同名 Mapper 互相覆盖
@MapperScan(value = "com.teamcollab.mapper", nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class TeamCollabApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamCollabApplication.class, args);
    }
}
