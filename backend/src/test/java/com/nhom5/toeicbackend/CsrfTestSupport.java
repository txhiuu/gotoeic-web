package com.nhom5.toeicbackend;

import com.jayway.jsonpath.JsonPath;
import com.nhom5.toeicbackend.config.AuthSessionHelper;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tiện ích dùng chung cho các test MockMvc lấy và đính kèm X-CSRF-TOKEN hợp lệ từ GET /api/auth/csrf.
 */
final class CsrfTestSupport {

    static final String CSRF_HEADER = AuthSessionHelper.CSRF_HEADER_NAME;

    record CsrfSession(MockHttpSession session, String token) {
    }

    private CsrfTestSupport() {
    }

    static CsrfSession startAnonymousSession(MockMvc mockMvc) throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = fetchToken(mockMvc, session);
        return new CsrfSession(session, token);
    }

    static String fetchToken(MockMvc mockMvc, MockHttpSession session) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession resolvedSession = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(resolvedSession, "GET /api/auth/csrf phải khởi tạo HttpSession");
        String token = JsonPath.read(res.getResponse().getContentAsString(), "$.csrfToken");
        assertNotNull(token);
        assertFalse(token.isBlank());
        return token;
    }

    static MockHttpServletRequestBuilder withCsrf(
            MockMvc mockMvc,
            MockHttpSession session,
            MockHttpServletRequestBuilder builder) throws Exception {
        String token = fetchToken(mockMvc, session);
        return builder.session(session).header(CSRF_HEADER, token);
    }

    static MockHttpServletRequestBuilder withAnonCsrf(
            MockMvc mockMvc,
            MockHttpServletRequestBuilder builder) throws Exception {
        CsrfSession anon = startAnonymousSession(mockMvc);
        return builder.session(anon.session()).header(CSRF_HEADER, anon.token());
    }

    static MockHttpSession loginWithCsrf(MockMvc mockMvc, String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(withAnonCsrf(mockMvc, post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }
}
