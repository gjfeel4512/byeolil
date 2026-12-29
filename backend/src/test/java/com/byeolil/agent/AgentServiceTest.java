package com.byeolil.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.byeolil.agent.AgentService.Action;
import com.byeolil.agent.AgentService.Turn;
import com.byeolil.domain.CaseStatus;
import com.byeolil.mapper.AgentLogMapper;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.service.CaseService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.CustomerIn;
import com.byeolil.web.IngestController.GuardianIn;
import com.byeolil.web.IngestController.Period;
import com.byeolil.web.IngestController.TxBatch;
import com.byeolil.web.IngestController.TxIn;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** 언어 모델은 가짜로 바꿔, 모델이 무엇을 답하든 지켜져야 하는 것만 확인한다. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:agent;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("test")
class AgentServiceTest {

    private static final LocalDate END = LocalDate.of(2026, 9, 30);
    @Autowired AgentTools tools;
    @Autowired IngestController ingest;
    @Autowired CustomerMapper customers;
    @Autowired CaseMapper cases;
    @Autowired CaseService caseService;
    @Autowired SimulationService simulation;
    @Autowired AgentLog agentLog;
    @Autowired AgentLogMapper logs;
    private final List<Map<String, Object>> seen = new ArrayList<>();

    @BeforeEach
    void load() {
        ingest.customers(List.of(new CustomerIn(1, "가", 1950, "서울", "010-0000-0001",
                List.of(new GuardianIn("나", "자녀", "010-0000-1001")))));
        List<TxIn> list = new ArrayList<>();
        for (int i = 0; i <= 40; i++) {
            list.add(new TxIn("A" + i, 1, END.minusDays(i).atTime(12, 0), i < 7 ? 20_000 : 10_000, "마트", "가게"));
        }
        ingest.transactions(new TxBatch(list));
        ingest.finish(new Period(END.minusDays(40), END.minusDays(5), END, END.plusDays(1)));
    }

    /** 준비한 답을 차례로 돌려주는 가짜 모델. */
    @SafeVarargs
    private AgentService.Reply ask(String text, Map<String, Object>... answers) {
        var queue = new ArrayList<>(List.of(answers));
        ChatModel fake = (messages, specs) -> {
            seen.clear();
            seen.addAll(messages);
            if (queue.isEmpty()) {
                throw new IllegalStateException("모델 꺼짐");
            }
            return queue.size() == 1 ? queue.get(0) : queue.remove(0);
        };
        return new AgentService(fake, tools, customers, cases, simulation, agentLog).reply(1, "c0ffee00", List.of(new Turn("user", text)));
    }

    private static Map<String, Object> say(String text) {
        return Map.of("role", "assistant", "content", text);
    }

    private static Map<String, Object> call(String name, Map<String, Object> args) {
        return Map.of("role", "assistant", "content", "",
                "tool_calls", List.of(Map.of("function", Map.of("name", name, "arguments", args))));
    }

    @Test
    void 위급한_말은_모델이_꺼져_있어도_119와_보호자_버튼을_띄운다() {
        for (String s : List.of("살려줘", "나 쓰러졌어", "숨이 안 쉬어져", "가슴이 너무 아파", "넘어졌는데 못 일어나겠어")) {
            assertThat(ask(s).actions()).as(s).containsExactly(Action.CALL_119, Action.HELP);
        }
        assertThat(ask("그냥 죽고 싶어").actions()).contains(Action.CALL_109, Action.CALL_119);
    }

    @Test
    void 도움을_말하면_모델이_도구를_안_불러도_버튼을_띄우고_직접_알리지는_않는다() {
        assertThat(ask("좀 도와줘", say("네")).actions()).containsExactly(Action.HELP);
        assertThat(ask("무서워", call("propose_help", Map.of()), say("버튼을 눌러 주세요")).actions())
                .containsExactly(Action.HELP);
        assertThat(cases.findActive(1)).isNull();
    }

    @Test
    void 별일_없다는_말은_진행_중인_확인이_있을_때만_버튼이_되고_자동으로_닫지_않는다() {
        assertThat(ask("별일 없어", call("propose_safe", Map.of()), say("다행이에요")).actions()).isEmpty();
        caseService.requestHelp(1, simulation.now());
        var reply = ask("이제 괜찮아", say("다행이에요"));
        assertThat(reply.actions()).containsExactly(Action.SAFE);
        assertThat(reply.caseId()).isEqualTo(cases.findActive(1).id());
        assertThat(cases.findActive(1).status()).isEqualTo(CaseStatus.GUARDIAN_NOTIFIED);
    }

    @Test
    void 소비_합계는_서버가_계산해_모델에_넘긴다() {
        ask("일주일 동안 얼마 썼어?", call("get_spending", Map.of("days", 8)), say("알려 드렸어요"));
        // 시계는 10-01 08:00이라 최근 8일은 9-24~10-01, 결제는 2만원씩 7건이다
        assertThat(seen.get(seen.size() - 1).get("content").toString())
                .contains("합계 140,000원, 7건").contains("직전 8일 합계 80,000원, 그때보다 60,000원 늘었음");
    }

    @Test
    void 모델이_꺼졌거나_도구만_계속_부르면_안내_문구로_끝난다() {
        assertThat(ask("안녕").text()).contains("잠시 뒤에");
        assertThat(ask("안녕", call("get_status", Map.of())).text()).contains("잠시 뒤에");
    }

    @Test
    void 짧은_부탁은_모델_없이_답하고_정보를_묻는_말은_모델로_넘긴다() {
        assertThat(ask("보호자한테 연락해줘").actions()).containsExactly(Action.HELP);
        assertThat(ask("나 별일 없어").text()).contains("다행");
        var info = ask("내 보호자 알려줘", say("나님이에요"));
        assertThat(info.actions()).isEmpty();
        assertThat(info.text()).isEqualTo("나님이에요");
        assertThat(ask("내 예산 괜찮아?", say("넉넉해요")).text()).isEqualTo("넉넉해요");
    }

    @Test
    void 모델_답에서_한자와_없는_버튼_안내를_지운다() {
        assertThat(ask("보호자가 누구야?", say("김민수叔叔(자녀)예요. 버튼을 눌러 주세요.")).text()).isEqualTo("김민수(자녀)예요.");
        assertThat(ask("음", say("버튼을 눌러 주세요.")).text()).contains("잠시 뒤에");
    }

    @Test
    void 질문과_답을_경로와_도구까지_남기고_번호는_가리며_본인이_지울_수_있다() {
        logs.deleteByCustomer(1);
        ask("내 번호 010-1234-5678인데 1,234,567,890원 있어?", call("get_money", Map.of()), say("그래요"));
        ask("살려줘");
        ask("안녕");
        var rows = logs.find(null, 10);
        assertThat(rows).extracting("route").containsExactly(Route.FAILED, Route.EMERGENCY, Route.MODEL);
        assertThat(rows.get(2).question()).isEqualTo("내 번호 [번호]인데 1,234,567,890원 있어?");
        assertThat(rows.get(2).answer()).isEqualTo("그래요");
        assertThat(rows.get(2).tools()).isEqualTo("get_money");
        assertThat(rows.get(1).actions()).isEqualTo("CALL_119 HELP");
        assertThat(logs.find(Route.EMERGENCY, 10)).hasSize(1);
        assertThat(logs.stats()).hasSize(3);
        assertThat(AgentLog.mask("김민수님과 김영자", List.of("김민수", "김영자"))).isEqualTo("[이름]님과 [이름]");
        logs.deleteByCustomer(1);
        assertThat(logs.find(null, 10)).isEmpty();
    }

    @Test
    void 화면_설정을_부탁해도_보호자_버튼을_띄우지_않는다() {
        for (String q : List.of("화이트 모드로 변경해줘", "다크모드 화이트 모드 변경 가능해?", "글씨 크게 해줘")) {
            var r = ask(q, call("propose_help", Map.of()), say("버튼을 눌러 주세요!"));
            assertThat(r.actions()).as(q).isEmpty();
            assertThat(r.text()).as(q).contains("바꿀 수 없어요");
        }
    }

    @Test
    void 앱이_모르는_것은_모델이_지어내지_못하게_정해진_말로_답한다() {
        for (String q : List.of("오늘 날씨 어때?", "비밀번호 바꿔줘", "뉴스 알려줘")) {
            assertThat(ask(q, say("오늘은 흐려요")).text()).as(q).contains("수 없어요");
        }
        assertThat(ask("안녕", say("따뜻하게 다раИ세요")).text()).isEqualTo("따뜻하게 다세요");
    }

    @Test
    void 모델이_스스로_띄운_보호자_버튼은_무슨_버튼인지_정해진_말로_알린다() {
        var r = ask("노래 틀어줘", call("propose_help", Map.of()), say("틀어 드릴게요. 버튼을 눌러 주세요!"));
        assertThat(r.actions()).containsExactly(Action.HELP);
        assertThat(r.text()).contains("보호자에게 바로 알림이 가요").doesNotContain("틀어 드릴게요");
    }

    @Test
    void 모델이_도구를_부르지_않아도_분류별_금액과_지난달_비교를_알고_있다() {
        ask("마트에서 얼마 썼어?", say("네"));
        // 시계는 10-01 08:00. 9월은 1~23일 1만원씩, 24~30일 2만원씩이다
        assertThat(seen.get(0).get("content").toString()).contains("- 마트: 이번 달 0원, 지난달 같은 날까지 0원(이번 달이 같음), 지난달 전체 370,000원",
                "보호자: 나(자녀)");
        simulation.nextDay();
        assertThat(tools.money(1)).contains("이번 달 소비 0원");
        simulation.reset();
    }

    @Test
    void 약과_투자_질문은_모델에_맡기지_않고_소비_질문은_막지_않는다() {
        for (String q : List.of("두통약 뭐 먹을까?", "혈압약 더 먹어도 돼?", "머리가 아파", "요즘 어지러워")) {
            assertThat(ask(q, say("모델")).text()).as(q).contains("병원");
        }
        assertThat(ask("주식 뭐 살까?", say("모델")).text()).contains("권해 드릴 수 없어요");
        for (String q : List.of("약국에서 얼마 썼어?", "내 주식 계좌 얼마야?", "병원비 얼마나 나왔어?")) {
            assertThat(ask(q, say("모델")).text()).as(q).isEqualTo("모델");
        }
    }

    @Test
    void 사기로_보이는_말은_모델을_거치지_않고_112를_안내한다() {
        for (String q : List.of("검찰이라면서 안전계좌로 돈을 보내래", "아들이 상품권 사서 번호 보내 달래", "모르는 사람이 돈을 입금했어",
                "카드 비밀번호 알려 달래", "보이스피싱 당한 것 같아", "원격 앱을 설치하래")) {
            assertThat(ask(q).actions()).as(q).contains(Action.CALL_112, Action.HELP);
        }
        for (String q : List.of("은행에 얼마 있어?", "상품권 산 적 있어?", "이번 달에 들어온 돈 알려줘", "비밀번호 바꿔줘", "엄마한테 돈 보냈어")) {
            assertThat(ask(q, say("네")).actions()).as(q).doesNotContain(Action.CALL_112);
        }
    }
}
