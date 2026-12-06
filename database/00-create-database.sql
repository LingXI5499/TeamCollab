-- 00-create-database.sql
-- 多租户团队任务协作系统：创建数据库
CREATE DATABASE IF NOT EXISTS teamtask
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE teamtask;
SET NAMES utf8mb4;
