package com.byeolil.agent;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("byeolil.agent")
public record AgentProperties(String url, String model) {
}
