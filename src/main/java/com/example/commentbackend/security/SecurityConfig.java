package com.example.commentbackend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SecurityConfig {

    @Bean
    public FilterRegistrationBean<ApiKeyAuthFilter> apiKeyFilterRegistration(
            @Value("${security.api-key:}") String apiKey) {

        FilterRegistrationBean<ApiKeyAuthFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new ApiKeyAuthFilter(apiKey));
        registration.addUrlPatterns("/api/comments", "/api/comments/*");
        registration.setOrder(1);
        registration.setName("apiKeyAuthFilter");
        return registration;
    }
}
