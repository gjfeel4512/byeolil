package com.byeolil.auth;

import com.byeolil.mapper.MemberMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 고객 데이터는 본인만, 시연 시계와 데이터 적재는 관리자만 쓴다. 관리자도 고객의 내역은 볼 수 없다.
 * CSRF 토큰 대신 SameSite=Strict 쿠키와 LocalRequestFilter의 Origin 검사로 막는다.
 */
@Configuration
public class SecurityConfig {

    private static final String ADMIN = "admin";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(MemberMapper members, PasswordEncoder encoder,
                             @Value("${byeolil.admin-password}") String adminPassword) {
        if (adminPassword.isBlank()) {
            throw new IllegalStateException(".env의 BYEOLIL_ADMIN_PASSWORD가 비어 있습니다.");
        }
        String adminHash = encoder.encode(adminPassword);
        return loginId -> {
            if (ADMIN.equals(loginId)) {
                return new Member(ADMIN, adminHash, null);
            }
            MemberMapper.Login m = members.find(loginId);
            if (m == null) {
                throw new UsernameNotFoundException(loginId);
            }
            return new Member(loginId, m.password(), m.customerId());
        };
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint needLogin = (req, res, e) -> write(res, 401, "로그인이 필요합니다.");
        return http
                .csrf(c -> c.disable())
                .requestCache(c -> c.disable())
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/customers/{customerId}/**").access((auth, ctx) ->
                                new AuthorizationDecision(auth.get().getPrincipal() instanceof Member m
                                        && String.valueOf(m.customerId()).equals(ctx.getVariables().get("customerId"))))
                        .requestMatchers(HttpMethod.GET, "/api/customers").hasRole("ADMIN")
                        .requestMatchers("/api/admin/**", "/api/ingest/**").hasRole("ADMIN")
                        .requestMatchers("/api/me").authenticated()
                        .anyRequest().denyAll())
                .formLogin(f -> f.loginProcessingUrl("/api/login")
                        .successHandler((req, res, auth) -> res.setStatus(204))
                        .failureHandler((req, res, e) -> write(res, 401, "아이디나 비밀번호가 맞지 않습니다.")))
                .httpBasic(b -> b.authenticationEntryPoint(needLogin)) // 데이터 적재 스크립트용
                .logout(l -> l.logoutUrl("/api/logout").logoutSuccessHandler((req, res, auth) -> res.setStatus(204)))
                .exceptionHandling(e -> e.authenticationEntryPoint(needLogin)
                        .accessDeniedHandler((req, res, x) -> write(res, 403, "권한이 없습니다.")))
                .build();
    }

    private static void write(HttpServletResponse res, int status, String detail) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"status\":%d,\"detail\":\"%s\"}".formatted(status, detail));
    }
}
