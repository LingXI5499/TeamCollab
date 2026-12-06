/**
 * 事务消息：事件写入与投递（阶段 0 已交付，各线只管调用）
 * <p>
 * 数据访问：接口只声明方法，SQL 一律写在 resources/mapper/outbox/ 下的 XML（禁止注解 SQL）。
 * <p>
 * 归属：阶段 0
 */
package com.teamcollab.mapper.outbox;
