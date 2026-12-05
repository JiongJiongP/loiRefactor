package com.scf.ploi.demo.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 保函 DDD 重构 DEMO 启动类。
 * scanBasePackages 覆盖 com.scf，统一装配 ploi / general / bill 三个上下文的组件。
 */
@SpringBootApplication(scanBasePackages = "com.scf")
public class ScfploiDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScfploiDemoApplication.class, args);
    }
}
