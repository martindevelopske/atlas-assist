package com.atlas.assist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AtlasAssistApplication {

    public static void main(String[] args) {
        SpringApplication.run(AtlasAssistApplication.class, args);
    }
}
