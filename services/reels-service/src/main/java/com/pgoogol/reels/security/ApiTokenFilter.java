package com.pgoogol.reels.security;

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

/** Żądanie bez tokenu idzie dalej: o odmowie decydują reguły w {@code SecurityConfig}. */
@RequiredArgsConstructor
public class ApiTokenFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final ApiSecurityProperties properties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (carries(properties.apiToken(), header)) {

            authenticate("ROLE_API");
        } else if (carries(properties.extensionToken(), header)) {

            authenticate("ROLE_EXTENSION");
        }
        filterChain.doFilter(request, response);
    }

    private static boolean carries(String token, @Nullable String header) {

        if (token.isBlank()) {

            return false;
        }
        String actual = Objects.requireNonNullElse(header, "");
        String expected = BEARER + token;
        byte[] actualBytes = actual.getBytes(StandardCharsets.UTF_8);
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        // porównanie w stałym czasie: czas odpowiedzi nie zdradza, ile znaków się zgadza
        return MessageDigest.isEqual(actualBytes, expectedBytes);
    }

    private static void authenticate(String role) {

        SimpleGrantedAuthority authority = new SimpleGrantedAuthority(role);
        UsernamePasswordAuthenticationToken authentication =
            UsernamePasswordAuthenticationToken.authenticated("token", null, List.of(authority));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }
}
