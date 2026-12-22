package com.pgoogol.reels;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// bez konta domyślnego: jedynym uwierzytelnieniem jest token API
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class ReelsApplication {

    public static void main(String[] args) {

        SpringApplication.run(ReelsApplication.class, args);
    }
}
