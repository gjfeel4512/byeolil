package com.byeolil;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/** 실제 HTTP로 로그인과 권한을 확인한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:security;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("test")
class SecurityTest {

    @Value("${local.server.port}") int port;

    private HttpResponse<String> call(HttpClient c, String method, String path, String type, String body, String... headers)
            throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path)).header("Content-Type", type)
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        if (headers.length > 0) {
            b.headers(headers);
        }
        return c.send(b.build(), BodyHandlers.ofString());
    }

    private int status(HttpClient c, String method, String path) throws Exception {
        return call(c, method, path, "application/json", null).statusCode();
    }

    private HttpClient login(String id, String password, int expected) throws Exception {
        HttpClient c = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var r = call(c, "POST", "/login", "application/x-www-form-urlencoded", "username=" + id + "&password=" + password);
        assertThat(r.statusCode()).isEqualTo(expected);
        if (expected == 204) {
            assertThat(r.headers().firstValue("Set-Cookie").orElseThrow()).contains("HttpOnly", "SameSite=Strict");
        }
        return c;
    }

    @BeforeEach
    void seed() throws Exception {
        String basic = "Basic " + Base64.getEncoder().encodeToString("admin:test-admin".getBytes());
        HttpClient script = HttpClient.newHttpClient();
        String body = """
                {"password":"pw","logins":[],"cards":[],"members":[
                 {"id":1,"name":"가","birthYear":1990,"region":"서울","phone":"1","loginId":"one"},
                 {"id":2,"name":"나","birthYear":1990,"region":"서울","phone":"2","loginId":"two"}]}""";
        assertThat(call(script, "POST", "/ingest/members", "application/json", body).statusCode()).isEqualTo(401);
        assertThat(call(script, "POST", "/ingest/members", "application/json", body, "Authorization", basic).statusCode())
                .isEqualTo(200);
        assertThat(call(script, "POST", "/ingest/finish", "application/json", """
                {"dataStart":"2026-08-01","evalStart":"2026-09-01","evalEnd":"2026-09-20","dataEnd":"2026-09-30"}""",
                "Authorization", basic).statusCode()).isEqualTo(200);
    }

    @Test
    void 로그인하지_않으면_아무것도_볼_수_없다() throws Exception {
        HttpClient c = HttpClient.newHttpClient();
        for (String p : new String[] {"/me", "/customers", "/customers/1/money", "/customers/1/cards", "/admin/status"}) {
            var r = call(c, "GET", p, "application/json", null);
            assertThat(r.statusCode()).as(p).isEqualTo(401);
            assertThat(r.headers().firstValue("WWW-Authenticate")).isEmpty();
        }
        login("one", "wrong", 401);
        login("nobody", "pw", 401);
    }

    @Test
    void 본인_데이터만_열리고_관리자_기능은_막힌다() throws Exception {
        HttpClient c = login("one", "pw", 204);
        assertThat(call(c, "GET", "/me", "application/json", null).body()).contains("\"id\":1").doesNotContain("pw");
        assertThat(status(c, "GET", "/customers/1/money")).isEqualTo(200);
        for (String p : new String[] {"/customers/2/money", "/customers/2/ledger", "/customers/2/cards", "/customers/01/money",
                "/customers", "/admin/status", "/admin/agent-logs", "/admin/agent-logs.csv"}) {
            assertThat(status(c, "GET", p)).as(p).isEqualTo(403);
        }
        assertThat(status(c, "DELETE", "/customers/2/agent")).isEqualTo(403);
        assertThat(status(c, "POST", "/customers/2/help")).isEqualTo(403);
        assertThat(status(c, "POST", "/admin/reset")).isEqualTo(403);
        assertThat(status(c, "POST", "/ingest/members")).isEqualTo(403);
        assertThat(status(c, "POST", "/logout")).isEqualTo(204);
        assertThat(status(c, "GET", "/customers/1/money")).isEqualTo(401);
    }

    @Test
    void 시연_비밀번호를_바꾸면_예전_것으로는_들어갈_수_없다() throws Exception {
        String basic = "Basic " + Base64.getEncoder().encodeToString("admin:test-admin".getBytes());
        for (String[] change : new String[][] {{"new-pw", "pw"}, {"pw", "new-pw"}}) {
            assertThat(call(HttpClient.newHttpClient(), "POST", "/ingest/password", "application/json",
                    "{\"password\":\"" + change[0] + "\"}", "Authorization", basic).statusCode()).isEqualTo(200);
            login("one", change[0], 204);
            login("one", change[1], 401);
        }
        assertThat(status(login("one", "pw", 204), "POST", "/ingest/password")).isEqualTo(403);
    }

    @Test
    void 관리자는_시연을_진행하지만_고객의_내역은_볼_수_없다() throws Exception {
        HttpClient c = login("admin", "test-admin", 204);
        assertThat(status(c, "GET", "/admin/status")).isEqualTo(200);
        assertThat(status(c, "GET", "/customers")).isEqualTo(200);
        assertThat(status(c, "GET", "/customers/1/money")).isEqualTo(403);
    }

    @Test
    void 별이_대화는_관리자가_이름_없이_보고_CSV로_받으며_수식은_실행되지_않는다() throws Exception {
        HttpClient user = login("one", "pw", 204);
        assertThat(call(user, "POST", "/customers/1/agent", "application/json",
                "{\"conversation\":\"c0ffee00\",\"messages\":[{\"role\":\"user\",\"content\":\"=1+1 살려줘\"}]}").statusCode()).isEqualTo(200);
        HttpClient admin = login("admin", "test-admin", 204);
        var json = call(admin, "GET", "/admin/agent-logs", "application/json", null).body();
        assertThat(json).contains("살려줘", "EMERGENCY").doesNotContain("customerId");
        assertThat(call(admin, "GET", "/admin/agent-logs.csv", "application/json", null).body()).contains("\"'=1+1 살려줘\"");
        assertThat(status(user, "DELETE", "/customers/1/agent")).isEqualTo(204);
        assertThat(call(admin, "GET", "/admin/agent-logs", "application/json", null).body()).doesNotContain("살려줘");
    }
}
