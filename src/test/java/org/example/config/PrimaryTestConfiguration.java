package org.example.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.testing.FakeTicker;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

@TestConfiguration
public class PrimaryTestConfiguration {

    @Bean
    public FakeTicker fakeTicker() {
        return new FakeTicker();
    }

    @Bean
    @Primary
    public CaffeineCache caffeineUserCache(FakeTicker fakeTicker) {
        return new CaffeineCache("usersCache", Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(5))
                .initialCapacity(1)
                .maximumSize(100)
                .recordStats()
                .ticker(fakeTicker::read)
                .build());
    }

}
