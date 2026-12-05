package com.smartquote;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 智选报价云业务服务启动类。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SmartQuoteApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartQuoteApplication.class, args);
    }
}
