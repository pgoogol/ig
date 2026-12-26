package com.pgoogol.reels.config;

import com.pgoogol.reels.security.ApiSecurityProperties;
import com.pgoogol.reels.security.ApiTokenFilter;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import com.pgoogol.reels.shared.exception.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * REST bez sesji: każde żądanie niesie token w nagłówku. Przeglądarka nie dokłada
 * go sama, więc ochrona CSRF nie ma tu czego chronić.
 */
@Slf4j
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain apiSecurity(HttpSecurity http, ApiSecurityProperties properties,
                                           AuthenticationEntryPoint unauthorizedEntryPoint) {

        if (!properties.hasToken()) {

            log.warn("Brak REELS_API_TOKEN: REST odrzuci każde żądanie");
        }
        ApiTokenFilter apiTokenFilter = new ApiTokenFilter(properties);
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'")))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(exceptions ->
                exceptions.authenticationEntryPoint(unauthorizedEntryPoint))
            .addFilterBefore(apiTokenFilter, AnonymousAuthenticationFilter.class)
            .build();
    }

    /** Odmowa przechodzi przez wspólną obsługę błędów, żeby miała ten sam kształt. */
    @Bean
    public AuthenticationEntryPoint unauthorizedEntryPoint(
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {

        return (request, response, cause) -> {

            UnauthorizedException unauthorized = new UnauthorizedException(
                ErrorCodes.UNAUTHORIZED, ExceptionMessageConstants.UNAUTHORIZED);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            resolver.resolveException(request, response, null, unauthorized);
        };
    }
}
