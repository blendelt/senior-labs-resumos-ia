package com.seniorlabs.resumos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ResumosApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResumosApplication.class, args);
    }
}
