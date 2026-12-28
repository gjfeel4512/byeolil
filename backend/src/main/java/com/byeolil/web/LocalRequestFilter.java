package com.byeolil.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 사용자가 열어 둔 다른 웹사이트가 이 서버를 호출하지 못하게 막는다. 로그인 처리보다 먼저 돈다.
 * 교차 사이트 요청(CSRF)과 외부 도메인을 내 PC로 연결하는 DNS 리바인딩이 대상이다.
 * HTTP로 접속하면 브라우저가 Sec-Fetch-Site를 보내지 않으므로 Origin도 함께 본다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LocalRequestFilter extends OncePerRequestFilter {

    private static final Pattern LOCAL_HOST = Pattern.compile("localhost|\\d{1,3}(\\.\\d{1,3}){3}|\\[?[0-9a-fA-F:]+]?");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if ("cross-site".equals(req.getHeader("Sec-Fetch-Site"))
                || foreignOrigin(req)
                || !LOCAL_HOST.matcher(req.getServerName()).matches()) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(req, res);
    }

    private static boolean foreignOrigin(HttpServletRequest req) {
        String origin = req.getHeader("Origin");
        return origin != null && !origin.replaceFirst("^https?://", "").equalsIgnoreCase(req.getHeader("Host"));
    }
}
