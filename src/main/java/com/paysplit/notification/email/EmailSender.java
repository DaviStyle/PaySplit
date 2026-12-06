package com.paysplit.notification.email;

/** Port for transactional email. Adapters: Resend (real) and Log (local only). */
public interface EmailSender {

    void send(String to, String subject, String textBody);
}
