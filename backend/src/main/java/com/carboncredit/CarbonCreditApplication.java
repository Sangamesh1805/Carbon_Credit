package com.carboncredit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Carbon Credit Platform — Main Application Entry Point.
 *
 * Blockchain-enabled IoT carbon-emission monitoring
 * and carbon-credit trading prototype.
 */
@SpringBootApplication
@EnableScheduling
public class CarbonCreditApplication {

    public static void main(String[] args) {
        SpringApplication.run(CarbonCreditApplication.class, args);
    }
}
