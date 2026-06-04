package com.interpreter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync   // 开启异步支持，翻译调用在异步线程执行
public class InterpreterApplication {
    public static void main(String[] args) {
        SpringApplication.run(InterpreterApplication.class, args);
    }
}
