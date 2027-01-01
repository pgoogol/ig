package com.pgoogol.reels.api.session;

import static com.pgoogol.reels.api.ApiRequests.fromExtension;
import static com.pgoogol.reels.api.ApiRequests.withJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.config.DomainConfig;
import com.pgoogol.reels.config.SecurityConfig;
import com.pgoogol.reels.security.ApiSecurityProperties;
import com.pgoogol.reels.security.LoginService;
import com.pgoogol.reels.security.WebLoginProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Droga przeglądarki: ciasteczko CSRF, hasło, sesja, wylogowanie. */
@WebMvcTest(controllers = SessionController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfig.class, LoginService.class, DomainConfig.class})
@EnableConfigurationProperties({ApiSecurityProperties.class, WebLoginProperties.class})
class SessionControllerTest {

    private static final String SESSION = "/reels/api/v1/session";
    private static final String GOOD = """
        {"password": "test-password"}""";
    private static final String BAD = """
        {"password": "zle-haslo"}""";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("rozszerzenie sprawdza tu swój token")
    void get_whenTokenBelongsToExtension_returnsNoContent() throws Exception {

        // when / then
        mockMvc.perform(fromExtension(get(SESSION)))
            .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("niezalogowana przeglądarka dostaje 401 i token CSRF, ale nie sesję")
    void get_whenNobodyIsLoggedIn_returnsUnauthorizedWithCsrfCookie() throws Exception {

        // when
        MvcResult result = mockMvc.perform(get(SESSION))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andReturn();

        // then
        assertThat(result.getResponse().getCookie("XSRF-TOKEN")).isNotNull();
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    @DisplayName("dobre hasło zakłada sesję, a wylogowanie ją kończy")
    void logIn_whenPasswordIsCorrect_opensSession() throws Exception {

        // given
        Cookie csrf = csrfCookie();

        // when
        MockHttpSession session = logIn(csrf);

        // then
        mockMvc.perform(get(SESSION).session(session)).andExpect(status().isNoContent());
        mockMvc.perform(withCsrf(delete(SESSION).session(session), csrf))
            .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("złe hasło daje 401 z własnym kodem i nie zakłada sesji")
    void logIn_whenPasswordIsWrong_returnsUnauthorized() throws Exception {

        // when
        MvcResult result = mockMvc.perform(withCsrf(withJson(post(SESSION), BAD), csrfCookie()))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("WRONG_PASSWORD"))
            .andReturn();

        // then
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    @DisplayName("puste hasło nie liczy się jako próba zgadywania")
    void logIn_whenPasswordIsBlank_returnsBadRequest() throws Exception {

        // when / then
        mockMvc.perform(withCsrf(withJson(post(SESSION), "{\"password\": \" \"}"), csrfCookie()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("żądanie zmieniające stan bez tokenu CSRF nie przejdzie, nawet z sesją")
    void logOut_whenCsrfTokenIsMissing_returnsForbidden() throws Exception {

        // given
        MockHttpSession session = logIn(csrfCookie());

        // when / then
        mockMvc.perform(delete(SESSION).session(session))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    @DisplayName("zły token w nagłówku nie ratuje się sesją")
    void get_whenTokenIsWrong_ignoresSession() throws Exception {

        // given
        MockHttpSession session = logIn(csrfCookie());

        // when / then
        mockMvc.perform(get(SESSION).session(session)
                .header(HttpHeaders.AUTHORIZATION, "Bearer zly-token"))
            .andExpect(status().isUnauthorized());
    }

    private MockHttpSession logIn(Cookie csrf) throws Exception {

        MvcResult result = mockMvc.perform(withCsrf(withJson(post(SESSION), GOOD), csrf))
            .andExpect(status().isNoContent())
            .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Cookie csrfCookie() throws Exception {

        MvcResult result = mockMvc.perform(get(SESSION)).andReturn();
        return result.getResponse().getCookie("XSRF-TOKEN");
    }

    /** To samo, co robi front: wartość ciasteczka powtórzona w nagłówku. */
    private static MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request,
                                                          Cookie csrf) {

        return request.cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
    }
}
