package com.pgoogol.reels.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class ApiTokenFilterTest {

    @AfterEach
    void forgetLogin() {

        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("nieustawiony token zamyka drogę, zamiast wpuszczać nagłówek bez tokenu")
    void doFilter_whenTokensAreNotSet_rejectsEmptyBearer() throws Exception {

        // given
        ApiTokenFilter filter = new ApiTokenFilter(new ApiSecurityProperties("", ""));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer ");

        // when
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        // then
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
