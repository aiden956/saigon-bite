package com.saigonbite.ofdh;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** OFDH, SaigonBite Online Food Delivery Hub Platform (Sprint 2 increment). Author: 523H0009. */
@SpringBootApplication
public class OfdhApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")); // A-17: all times are Ho Chi Minh City time
        SpringApplication.run(OfdhApplication.class, args);
    }
}
