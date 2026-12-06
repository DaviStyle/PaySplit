package com.paysplit.notification;

import com.paysplit.notification.email.EmailSender;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;

/**
 * In-app notification + transactional email for key events.
 * The email is sent only after the surrounding database transaction commits, so a rolled-back split
 * never produces a "your split ran" email.
 */
@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final UserRepository users;
    private final EmailSender emailSender;
    private final TaskExecutor executor;
    private final Clock clock;

    public NotificationService(NotificationRepository repository, UserRepository users, EmailSender emailSender,
                               @org.springframework.beans.factory.annotation.Qualifier("applicationTaskExecutor") TaskExecutor executor,
                               Clock clock) {
        this.repository = repository;
        this.users = users;
        this.emailSender = emailSender;
        this.executor = executor;
        this.clock = clock;
    }

    @Transactional
    public void notify(Long userId, NotificationType type, String title, String body, boolean email) {
        repository.save(new Notification(userId, type, title, body, Instant.now(clock)));
        if (email) {
            User user = users.findById(userId).orElseThrow();
            String text = "Hi " + user.getFirstName() + ",\n\n" + body + "\n\n- PaySplit";
            sendEmailAfterCommit(user.getEmail(), "PaySplit: " + title, text);
        }
    }

    /** Email only (e.g. verification codes, which must not sit in the in-app feed). */
    public void emailOnly(String to, String subject, String text) {
        sendEmailAfterCommit(to, subject, text);
    }

    private void sendEmailAfterCommit(String to, String subject, String text) {
        Runnable send = () -> executor.execute(() -> emailSender.send(to, subject, text));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
