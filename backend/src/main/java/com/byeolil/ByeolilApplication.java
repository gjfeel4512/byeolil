package com.byeolil;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.byeolil.mapper")
public class ByeolilApplication {

    public static void main(String[] args) {
        SpringApplication.run(ByeolilApplication.class, args);
    }
}
