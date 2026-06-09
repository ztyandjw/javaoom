# Spring Boot HelloWorld + Prometheus + OOM 设计文档

## 概述

基于 OpenJDK 17 的极简 Spring Boot 应用，提供 HelloWorld 接口、Prometheus metrics 监控端点，以及用于演示容器 OOM 的内存膨胀接口。支持 Docker 和 Kubernetes 部署。

## 技术栈

| 组件 | 选型 |
|------|------|
| JDK | OpenJDK 17 |
| 构建 | Maven，Spring Boot 3.3.x |
| 框架 | spring-boot-starter-web |
| 监控 | spring-boot-starter-actuator + micrometer-registry-prometheus |
| 容器 | Docker 多阶段构建 |
| 编排 | Kubernetes Deployment + Service |

## 项目结构

```
javademo/
├── pom.xml
├── Dockerfile
├── k8s/
│   └── deployment.yaml
└── src/main/
    ├── java/com/demo/
    │   ├── Application.java
    │   └── controller/
    │       └── HelloController.java
    └── resources/
        └── application.yml
```

## 接口设计

### GET /hello
返回 `Hello, World!`，用于健康验证。

### GET /actuator/prometheus
暴露 Prometheus metrics，由 Micrometer 自动采集 JVM 指标（堆内存、GC、线程等）。

### GET /oom
循环分配 1MB 大小 byte 数组并存入静态 ArrayList，永不释放。堆内存限制 256MB 时约 250 次分配后触发 OutOfMemoryError，容器层面表现为 OOMKilled。

## OOM 机制

1. JVM 堆通过 `-Xmx256m` 限制为 256MB
2. 每次请求 `/oom` 分配 1MB 块放入 List
3. 约 250 个块后无法分配新对象，抛出 OutOfMemoryError
4. 容器/K8s 检测到进程异常退出，记录 OOMKilled

## 部署

### Docker
- 多阶段构建：maven:3.9-eclipse-temurin-17 编译 + eclipse-temurin:17-jre 运行
- JVM 参数：`-Xms128m -Xmx256m`
- 暴露端口 8080

### Kubernetes
- Deployment 设置 resources.limits.memory: 512Mi
- 当 `/oom` 触发后 JVM 堆满 + 堆外内存增长，超过 limit 被 K8s OOMKiller 终止
- Service ClusterIP 暴露 8080

## 约束

- 不加数据库、缓存、消息队列
- 不加认证、授权
- 不加前端页面
- 只保留 HelloWorld、Prometheus metrics、OOM 三个功能点
