package com.guimero.musicmatch.application.services;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class LocationConfiguration {
    @Bean public Clock locationClock(org.springframework.jdbc.core.JdbcTemplate jdbc) {
        return new DatabaseLocationClock(jdbc);
    }
}
