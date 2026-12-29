package com.pgoogol.reels.api.session;

import com.pgoogol.reels.security.LoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sesja przeglądarki. Hasło jest jedno, więc nie ma nazwy użytkownika. */
@RestController
@RequestMapping("/reels/api/v1/session")
@RequiredArgsConstructor
public class SessionController {

    private final SecurityContextRepository sessions = new HttpSessionSecurityContextRepository();
    private final LoginService loginService;

    /** Niezalogowanemu odmawia wcześniej {@code SecurityConfig}. */
    @GetMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void get() {

    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logIn(@Valid @RequestBody LoginRequest login, HttpServletRequest request,
                      HttpServletResponse response) {

        loginService.verify(login.password(), request.getRemoteAddr());
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_OWNER");
        SecurityContext owner = new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated("owner", null, List.of(authority)));
        sessions.saveContext(owner, request, response);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logOut(HttpSession session) {

        session.invalidate();
    }
}
