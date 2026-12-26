package com.formsai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FormsAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(FormsAiApplication.class, args);
    }
}
