package com.aidept.ops;

import com.aidept.ops.config.StorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(StorageProperties.class)
public class OpsPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpsPlatformApplication.class, args);
    }
}
