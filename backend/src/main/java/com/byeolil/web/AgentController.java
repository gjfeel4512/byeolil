package com.byeolil.web;

import com.byeolil.agent.AgentService;
import com.byeolil.agent.AgentService.Reply;
import com.byeolil.agent.AgentService.Turn;
import com.byeolil.mapper.AgentLogMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 이어지는 대화에 필요한 최근 대화는 화면이 함께 보낸다. 서버에는 분석용 기록만 남고 본인이 지울 수 있다. */
@RestController
@RequestMapping("/api")
public class AgentController {

    public record Message(
            @NotNull(message = "role이 필요합니다.")
            @Pattern(regexp = "user|assistant", message = "role은 user 또는 assistant여야 합니다.") String role,
            @NotBlank(message = "내용을 입력해 주세요.")
            @Size(max = 1000, message = "메시지는 1000자까지 보낼 수 있습니다.") String content) {
    }

    /** conversation은 대화창마다 화면이 만드는 임의 값으로, 이어진 질문을 묶어 보는 데만 쓴다. */
    public record Chat(@NotNull(message = "conversation이 필요합니다.")
                       @Pattern(regexp = "[0-9a-f-]{8,36}", message = "conversation 형식이 잘못되었습니다.") String conversation,
                       @NotEmpty(message = "메시지가 비어 있습니다.")
                       @Size(max = 12, message = "대화는 최근 12개까지 보낼 수 있습니다.")
                       List<@Valid Message> messages) {
    }

    private final AgentService agent;
    private final AgentLogMapper logs;

    public AgentController(AgentService agent, AgentLogMapper logs) {
        this.logs = logs;
        this.agent = agent;
    }

    @PostMapping("/customers/{id}/agent")
    public Reply chat(@PathVariable long id, @Valid @RequestBody Chat body) {
        return agent.reply(id, body.conversation(), body.messages().stream().map(m -> new Turn(m.role(), m.content())).toList());
    }

    @DeleteMapping("/customers/{id}/agent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forget(@PathVariable long id) {
        logs.deleteByCustomer(id);
    }
}
