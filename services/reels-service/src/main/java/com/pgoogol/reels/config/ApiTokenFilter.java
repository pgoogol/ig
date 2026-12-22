package com.pgoogol.reels.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Uwierzytelnia żądanie z poprawnym {@code Authorization: Bearer}. Żądanie bez
 * tokenu przepuszcza dalej, a o odmowie decydują reguły w {@link SecurityConfig}.
 */
@RequiredArgsConstructor
class ApiTokenFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final ApiSecurityProperties properties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (isValid(header)) {

            authenticate();
        }
        filterChain.doFilter(request, response);
    }

    private boolean isValid(@Nullable String header) {

        if (!properties.hasToken() || Objects.isNull(header) || !header.startsWith(BEARER)) {

            return false;
        }
        String token = header.substring(BEARER.length());
        byte[] actual = token.getBytes(StandardCharsets.UTF_8);
        String configured = properties.apiToken();
        byte[] expected = configured.getBytes(StandardCharsets.UTF_8);
        // porównanie w stałym czasie: czas odpowiedzi nie zdradza, ile znaków się zgadza
        return MessageDigest.isEqual(actual, expected);
    }

    private void authenticate() {

        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_API");
        UsernamePasswordAuthenticationToken authentication =
            UsernamePasswordAuthenticationToken.authenticated("api", null, List.of(authority));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
