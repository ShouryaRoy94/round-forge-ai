package com.prepguard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class PrepGuardApplication {
    public static void main(String[] args) {
        SpringApplication.run(PrepGuardApplication.class, args);
    }
}
