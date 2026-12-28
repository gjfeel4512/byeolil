package com.byeolil.agent;

import com.byeolil.agent.AgentService.Reply;
import com.byeolil.domain.Customer;
import com.byeolil.domain.Guardian;
import com.byeolil.mapper.AgentLogMapper;
import com.byeolil.mapper.AgentLogMapper.Row;
import com.byeolil.mapper.CustomerMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 별이의 질문과 답을 분석용으로 남긴다. 저장에 실패해도 사용자는 답을 받아야 하므로 예외를 밖으로 내지 않는다. */
@Component
public class AgentLog {

    static final int KEEP_DAYS = 90;
    private static final int MAX = 4000;
    private static final Logger log = LoggerFactory.getLogger(AgentLog.class);
    // 전화, 카드, 계좌, 주민번호처럼 숫자 9개 이상이 이어진 것. 쉼표를 쓰는 금액은 걸리지 않는다
    private static final Pattern NUMBER = Pattern.compile("\\d(?:[ -]?\\d){8,}");

    private final AgentLogMapper logs;
    private final CustomerMapper customers;

    public AgentLog(AgentLogMapper logs, CustomerMapper customers) {
        this.logs = logs;
        this.customers = customers;
    }

    void save(Customer c, String conversation, String question, Reply reply, Route route, List<String> tools, long millis) {
        try {
            List<String> names = new java.util.ArrayList<>(customers.guardians(c.id()).stream().map(Guardian::name).toList());
            names.add(c.name());
            LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
            logs.deleteBefore(now.minusDays(KEEP_DAYS));
            logs.insert(c.id(), new Row(0, conversation, now, mask(question, names), mask(reply.text(), names), route,
                    String.join(" ", tools), reply.actions().stream().map(Enum::name).collect(Collectors.joining(" ")),
                    millis));
        } catch (RuntimeException e) {
            log.warn("별이 대화 저장 실패: {}", e.getClass().getSimpleName()); // 내용이 로그 파일에 남지 않게 한다
        }
    }

    static String mask(String text, List<String> names) {
        String s = NUMBER.matcher(text).replaceAll("[번호]");
        for (String n : names) {
            s = n.length() < 2 ? s : s.replace(n, "[이름]");
        }
        return s.length() > MAX ? s.substring(0, MAX) : s;
    }
}
