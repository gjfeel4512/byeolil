package com.byeolil.web;

import com.byeolil.agent.AgentService;
import com.byeolil.agent.AgentService.Reply;
import com.byeolil.agent.AgentService.Turn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 대화는 서버에 저장하지 않는다. 화면이 최근 대화를 함께 보낸다. */
@RestController
@RequestMapping("/api")
public class AgentController {

    public record Message(
            @NotNull(message = "role이 필요합니다.")
            @Pattern(regexp = "user|assistant", message = "role은 user 또는 assistant여야 합니다.") String role,
            @NotBlank(message = "내용을 입력해 주세요.")
            @Size(max = 1000, message = "메시지는 1000자까지 보낼 수 있습니다.") String content) {
    }

    public record Chat(@NotEmpty(message = "메시지가 비어 있습니다.")
                       @Size(max = 12, message = "대화는 최근 12개까지 보낼 수 있습니다.")
                       List<@Valid Message> messages) {
    }

    private final AgentService agent;

    public AgentController(AgentService agent) {
        this.agent = agent;
    }

    @PostMapping("/customers/{id}/agent")
    public Reply chat(@PathVariable long id, @Valid @RequestBody Chat body) {
        return agent.reply(id, body.messages().stream().map(m -> new Turn(m.role(), m.content())).toList());
    }
}
