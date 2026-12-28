package com.byeolil.service;

import com.byeolil.ByeolilProperties;
import com.byeolil.domain.Notification;
import com.byeolil.mapper.CaseMapper;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/** 적재된 알림을 보내고, 실패하면 간격을 늘려 다시 시도한다. */
@Service
public class NotificationDispatcher {

    private final CaseMapper cases;
    private final MessageSender sender;
    private final ByeolilProperties props;

    public NotificationDispatcher(CaseMapper cases, MessageSender sender, ByeolilProperties props) {
        this.cases = cases;
        this.sender = sender;
        this.props = props;
    }

    public synchronized void dispatch(LocalDateTime now) {
        for (Notification n : cases.due(now)) {
            try {
                sender.send(n.idemKey(), n.phone(), n.body(), n.attempts());
            } catch (RuntimeException e) {
                int attempts = n.attempts() + 1;
                boolean giveUp = attempts >= props.maxSendAttempts();
                cases.markFailed(n.id(), giveUp ? "FAILED" : "PENDING", now.plusMinutes(10L << attempts),
                        e.getMessage());
                continue;
            }
            cases.markSent(n.id(), now);
        }
    }
}
