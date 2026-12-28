package com.byeolil.agent;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 내 PC에서 도는 Ollama를 호출한다. 대화와 소비 내용이 외부로 나가지 않고 사용료도 없다. */
@Component
public class OllamaChatModel implements ChatModel {

    private final RestClient client;
    private final AgentProperties props;

    public OllamaChatModel(AgentProperties props) {
        this.props = props;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.client = RestClient.builder().baseUrl(props.url()).requestFactory(factory).build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> chat(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        Map<String, Object> res = client.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("model", props.model(), "messages", messages, "tools", tools, "stream", false,
                        "think", false, "keep_alive", "30m",
                        "options", Map.of("num_ctx", 8192, "temperature", 0.3, "num_predict", 400)))
                .retrieve().body(new ParameterizedTypeReference<>() {
                });
        if (res == null || !(res.get("message") instanceof Map<?, ?> message)) {
            throw new IllegalStateException("모델 응답에 message가 없습니다.");
        }
        return (Map<String, Object>) message;
    }
}
