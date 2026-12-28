package com.byeolil;

import static org.assertj.core.api.Assertions.assertThat;

import com.byeolil.web.LocalRequestFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LocalRequestFilterTest {

    private static int status(String host, String fetchSite) throws Exception {
        var req = new MockHttpServletRequest("POST", "/api/admin/reset");
        req.setServerName(host);
        if (fetchSite != null) {
            req.addHeader("Sec-Fetch-Site", fetchSite);
        }
        var res = new MockHttpServletResponse();
        new LocalRequestFilter().doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void 내_화면과_스크립트의_요청은_통과한다() throws Exception {
        assertThat(status("localhost", "same-origin")).isEqualTo(200);
        assertThat(status("192.168.0.10", "same-origin")).isEqualTo(200);
        assertThat(status("127.0.0.1", null)).isEqualTo(200);
    }

    @Test
    void 다른_사이트의_요청과_외부_도메인은_막는다() throws Exception {
        assertThat(status("localhost", "cross-site")).isEqualTo(403);
        assertThat(status("evil.example", "same-origin")).isEqualTo(403);
    }
}
