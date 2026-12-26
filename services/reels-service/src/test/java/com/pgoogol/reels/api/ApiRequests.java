package com.pgoogol.reels.api;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Żądania z tokenem z {@code src/test/resources/config/application.yml}. */
public final class ApiRequests {

    private static final String BEARER = "Bearer test-token-test-token-test-token";

    private ApiRequests() {

    }

    public static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {

        return request.header(HttpHeaders.AUTHORIZATION, BEARER);
    }

    public static MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request,
                                                         String body) {

        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
