package com.paysplit.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local-only email adapter. Prints the message so you can copy verification codes while developing.
 * Never enabled in a deployment (EMAIL_PROVIDER=resend there).
 */
@Component
@ConditionalOnProperty(name = "paysplit.email.provider", havingValue = "log", matchIfMissing = true)
public class LogEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LogEmailSender.class);

    @Override
    public void send(String to, String subject, String textBody) {
        log.info("[DEV EMAIL] to={} subject=\"{}\"\n{}", to, subject, textBody);
    }
}
