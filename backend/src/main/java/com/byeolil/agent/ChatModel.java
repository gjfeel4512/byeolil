package com.byeolil.agent;

import java.util.List;
import java.util.Map;

/** 언어 모델 한 번 호출. 돌려주는 값은 role, content, tool_calls를 담은 assistant 메시지다. */
public interface ChatModel {
    Map<String, Object> chat(List<Map<String, Object>> messages, List<Map<String, Object>> tools);
}
