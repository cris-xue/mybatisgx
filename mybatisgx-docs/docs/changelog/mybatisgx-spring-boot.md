---
title: Spring Boot Starter 更新日志
slug: /changelog/mybatisgx-spring-boot
---

<!-- 手工维护：只记录 0.4.0 起的变更，版本号以 mybatisgx-spring-boot 仓库 tag 为准 -->

# Spring Boot Starter 更新日志

> MyBatisGX Spring Boot Starter 的版本线独立于核心框架，版本号不一一对应。
> 本页记录自 0.4.0 起的变更，更早版本请查看对应的 release tag。

## 版本线速查

| 版本线 | Starter | Spring Boot | Java |
|--------|---------|-------------|------|
| sb2 | `mybatisgx-spring-boot2-starter` / `mybatisgx-spring-boot2-mp-compat-starter` | 2.7.x | 8 |
| sb3 | `mybatisgx-spring-boot3-starter` / `mybatisgx-spring-boot3-mp-compat-starter` | 3.x | 17 |
| sb4 | `mybatisgx-spring-boot4-starter` | 4.x | 17 |

## 0.4.2（2026-08-29）

### 🐛 修复

- 修复 starter 之间的依赖不兼容问题，移除冲突与重复的传递依赖
- 优化 sb2 标准 starter、sb2 mp-compat starter、sb4 starter 的依赖声明

## 0.4.1（2026-08-28）

### ✨ 功能

- 在各 starter 的 `MybatisgxConfiguration` 中注册默认 ID 生成器

### 🔧 优化

- 删除废弃代码，精简 starter 依赖

## 0.4.0（2026-08-23）

### 🔌 MyBatis-Plus 共存

- 新增 `mybatisgx-spring-boot2-mp-compat-starter`、`mybatisgx-spring-boot3-mp-compat-starter`
- 共存模式下原有 MyBatis-Plus Mapper 无需改动，新代码可直接使用 MyBatisGX
- 完善 MyBatis-Plus 共存的自动装配与依赖适配
- 修复 MyBatis-Plus 分页在共存模式下不可用的问题

### 🚚 迁移体验

- 统一 starter 内的类命名（如 `MybatisgxScan`），工程整体迁移只需替换依赖，无需修改代码

### 🩹 修复与优化

- 修复配置为空时的空指针问题
- 删除废弃代码，优化 sb4 starter
- 补充 starter 单元测试
