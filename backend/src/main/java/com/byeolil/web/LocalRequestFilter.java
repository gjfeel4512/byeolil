package com.byeolil.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 로그인이 없는 로컬 시연용 서버를, 사용자가 열어 둔 다른 웹사이트가 호출하지 못하게 막는다.
 * 교차 사이트 요청(CSRF)과 외부 도메인을 내 PC로 연결하는 DNS 리바인딩이 대상이다. 로그인을 대신하지는 않는다.
 */
@Component
public class LocalRequestFilter extends OncePerRequestFilter {

    private static final Pattern LOCAL_HOST = Pattern.compile("localhost|\\d{1,3}(\\.\\d{1,3}){3}|\\[?[0-9a-fA-F:]+]?");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if ("cross-site".equals(req.getHeader("Sec-Fetch-Site"))
                || !LOCAL_HOST.matcher(req.getServerName()).matches()) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(req, res);
    }
}
