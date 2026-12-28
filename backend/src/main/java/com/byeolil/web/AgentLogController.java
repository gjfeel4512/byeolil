package com.byeolil.web;

import com.byeolil.agent.Route;
import com.byeolil.mapper.AgentLogMapper;
import com.byeolil.mapper.AgentLogMapper.Row;
import com.byeolil.mapper.AgentLogMapper.Stat;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 관리자용 별이 대화 분석. 누구의 대화인지는 내보내지 않는다. */
@RestController
@RequestMapping("/api/admin")
public class AgentLogController {

    public record Logs(List<Stat> stats, List<Row> rows) {
    }

    private final AgentLogMapper logs;

    public AgentLogController(AgentLogMapper logs) {
        this.logs = logs;
    }

    @GetMapping("/agent-logs")
    public Logs list(@RequestParam(required = false) Route route) {
        return new Logs(logs.stats(), logs.find(route, 100));
    }

    @GetMapping("/agent-logs.csv")
    public ResponseEntity<byte[]> csv() {
        String body = Stream.concat(
                Stream.of("번호,대화,시각,질문,답,경로,도구,버튼,걸린시간(ms)"),
                logs.find(null, 100_000).stream().map(r -> Stream.of(r.id(), r.conversation(), r.askedAt(), r.question(),
                        r.answer(), r.route(), r.tools(), r.actions(), r.millis())
                        .map(v -> cell(String.valueOf(v))).collect(Collectors.joining(",")))).collect(Collectors.joining("\r\n"));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"byeol-chat.csv\"")
                .body(("\uFEFF" + body).getBytes(StandardCharsets.UTF_8)); // BOM이 있어야 엑셀에서 한글이 깨지지 않는다
    }

    /** 사용자가 쓴 글이 엑셀에서 수식으로 실행되지 않게 앞에 작은따옴표를 붙인다. */
    static String cell(String v) {
        String safe = !v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 ? "'" + v : v;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
