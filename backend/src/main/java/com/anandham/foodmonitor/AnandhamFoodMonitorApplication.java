package com.anandham.foodmonitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AnandhamFoodMonitorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnandhamFoodMonitorApplication.class, args);
    }
}
