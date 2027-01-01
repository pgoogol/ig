package com.pgoogol.reels.config;

import com.pgoogol.reels.security.ApiSecurityProperties;
import com.pgoogol.reels.security.ApiTokenFilter;
import com.pgoogol.reels.security.WebLoginProperties;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Dwie drogi do REST. Nagłówek {@code Authorization} wybiera pierwszą, więc żądanie z tokenem
 * nigdy nie sięga do sesji, a przeglądarka nie omija ochrony CSRF.
 */
@Slf4j
@Configuration
public class SecurityConfig {

    private static final String SESSION = "/reels/api/v1/session";
    private static final String[] ADDING = {"/reels/api/v1/reels", "/reels/api/v1/imports"};
    private static final String[] PUBLIC = {"/actuator/health/**", "/actuator/info"};

    /**
     * Konsola może wszystko, a rozszerzenie tylko dodaje rolki. Bez sesji i CSRF, bo przeglądarka
     * nie dokłada nagłówka sama.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain tokenSecurity(HttpSecurity http, ApiSecurityProperties properties,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {

        if (properties.apiToken().isBlank()) {

            log.warn("Brak REELS_API_TOKEN: konsola nie ma dostępu do REST");
        }
        ApiTokenFilter apiTokenFilter = new ApiTokenFilter(properties);
        return withCommonRules(http, resolver)
            .securityMatcher(request ->
                Objects.nonNull(request.getHeader(HttpHeaders.AUTHORIZATION)))
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(requests -> requests
                .requestMatchers(PUBLIC).permitAll()
                .requestMatchers(HttpMethod.POST, ADDING).hasAnyRole("API", "EXTENSION")
                .requestMatchers(HttpMethod.GET, SESSION).hasAnyRole("API", "EXTENSION")
                .anyRequest().hasRole("API"))
            .addFilterBefore(apiTokenFilter, AnonymousAuthenticationFilter.class)
            .build();
    }

    /** Przeglądarka: sesję zakłada dopiero logowanie, więc obce żądania niczego nie zajmują. */
    @Bean
    public SecurityFilterChain browserSecurity(HttpSecurity http, WebLoginProperties properties,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {

        if (!properties.isEnabled()) {

            log.warn("Brak REELS_WEB_PASSWORD_HASH: logowanie w przeglądarce nie działa");
        }
        return withCommonRules(http, resolver)
            .csrf(CsrfConfigurer::spa)
            .authorizeHttpRequests(requests -> requests
                .requestMatchers(PUBLIC).permitAll()
                .requestMatchers(HttpMethod.POST, SESSION).permitAll()
                .anyRequest().authenticated())
            .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder(12);
    }

    /** Odmowy przechodzą przez wspólną obsługę błędów, żeby miały ten sam kształt. */
    private static HttpSecurity withCommonRules(HttpSecurity http,
                                                HandlerExceptionResolver resolver) {

        return http
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            // domyślna pamięć żądań zakładałaby sesję każdemu, komu odmówimy
            .requestCache(cache -> cache.requestCache(new NullRequestCache()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'")))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, cause) -> {

                    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                    resolver.resolveException(request, response, null, cause);
                })
                .accessDeniedHandler((request, response, cause) ->
                    resolver.resolveException(request, response, null, cause)));
    }
}
