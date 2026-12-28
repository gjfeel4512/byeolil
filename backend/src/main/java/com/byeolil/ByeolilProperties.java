package com.byeolil;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("byeolil")
public record ByeolilProperties(int selfCheckHours, int snoozeDays, int maxSendAttempts, String mockFailFirstPrefix) {
}
