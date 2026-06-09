# Spring Boot HelloWorld + Prometheus + OOM 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 创建极简 Spring Boot 应用，提供 /hello、/actuator/prometheus、/oom 三个端点，支持 Docker/K8s 部署。

**Architecture:** 单模块 Maven 项目，Spring Boot 3.3.x + Micrometer Prometheus。HelloController 集中处理三个端点。OOM 通过循环分配 1MB 内存块触发。

**Tech Stack:** OpenJDK 17, Spring Boot 3.3.9, Maven 3.9, Micrometer, Docker, Kubernetes

---

### Task 1: 创建 pom.xml

**Files:**
- Create: `pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.3.9</version>
        <relativePath/>
    </parent>

    <groupId>com.demo</groupId>
    <artifactId>javademo</artifactId>
    <version>1.0.0</version>
    <packaging>jar</packaging>
    <name>javademo</name>
    <description>Spring Boot HelloWorld with Prometheus metrics and OOM demo</description>

    <properties>
        <java.version>17</java.version>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
        <dependency>
            <groupId>io.micrometer</groupId>
            <artifactId>micrometer-registry-prometheus</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

---

### Task 2: 创建 application.yml

**Files:**
- Create: `src/main/resources/application.yml`

```yaml
server:
  port: 8080

spring:
  application:
    name: javademo

management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus
  endpoint:
    health:
      show-details: always
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: javademo
```

---

### Task 3: 创建 Application.java

**Files:**
- Create: `src/main/java/com/demo/Application.java`

```java
package com.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

---

### Task 4: 创建 HelloController.java

**Files:**
- Create: `src/main/java/com/demo/controller/HelloController.java`

```java
package com.demo.controller;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
public class HelloController {

    private static final List<byte[]> memoryHog = new ArrayList<>();
    private final Counter helloCounter;
    private final Counter oomCounter;

    public HelloController(MeterRegistry registry) {
        this.helloCounter = Counter.builder("hello.requests.total")
                .description("Total hello requests")
                .register(registry);
        this.oomCounter = Counter.builder("oom.triggers.total")
                .description("Total OOM triggers")
                .register(registry);
    }

    @GetMapping("/hello")
    public String hello() {
        helloCounter.increment();
        return "Hello, World!";
    }

    @GetMapping("/oom")
    public String oom() {
        oomCounter.increment();
        long allocatedMb = 0;
        try {
            while (true) {
                memoryHog.add(new byte[1024 * 1024]);
                allocatedMb++;
            }
        } catch (OutOfMemoryError e) {
            return "OOM triggered after allocating " + allocatedMb + " MB. Total held: " + (memoryHog.size()) + " MB";
        }
    }
}
```

---

### Task 5: 创建 Dockerfile

**Files:**
- Create: `Dockerfile`

```dockerfile
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/javademo-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "app.jar"]
```

---

### Task 6: 创建 K8s deployment.yaml

**Files:**
- Create: `k8s/deployment.yaml`

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: javademo
  labels:
    app: javademo
spec:
  replicas: 1
  selector:
    matchLabels:
      app: javademo
  template:
    metadata:
      labels:
        app: javademo
    spec:
      containers:
        - name: javademo
          image: javademo:1.0.0
          imagePullPolicy: IfNotPresent
          ports:
            - containerPort: 8080
          env:
            - name: JAVA_OPTS
              value: "-Xms128m -Xmx256m"
          resources:
            requests:
              memory: "256Mi"
              cpu: "100m"
            limits:
              memory: "512Mi"
              cpu: "500m"
          livenessProbe:
            httpGet:
              path: /actuator/health
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
          readinessProbe:
            httpGet:
              path: /actuator/health
              port: 8080
            initialDelaySeconds: 10
            periodSeconds: 5
---
apiVersion: v1
kind: Service
metadata:
  name: javademo
  labels:
    app: javademo
spec:
  type: ClusterIP
  ports:
    - port: 8080
      targetPort: 8080
      protocol: TCP
      name: http
  selector:
    app: javademo
```

---

## 验证清单

实现完成后，确认以下文件已创建：
- [x] `pom.xml` — Maven 配置
- [x] `src/main/resources/application.yml` — 应用配置
- [x] `src/main/java/com/demo/Application.java` — 入口类
- [x] `src/main/java/com/demo/controller/HelloController.java` — 控制器
- [x] `Dockerfile` — Docker 镜像构建
- [x] `k8s/deployment.yaml` — Kubernetes 部署清单
