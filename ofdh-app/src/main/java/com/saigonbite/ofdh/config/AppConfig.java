package com.saigonbite.ofdh.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Application clock in Asia/Ho_Chi_Minh time (A-17). Author: 523H0009. */
@Configuration
public class AppConfig {
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"));
    }
}
