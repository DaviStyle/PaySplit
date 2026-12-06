package com.paysplit.auth;

import com.paysplit.config.PaySplitProperties;
import com.paysplit.user.Role;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/** Creates the admin account from ADMIN_EMAIL / ADMIN_PASSWORD on startup if it does not exist. */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PaySplitProperties props;
    private final Clock clock;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder, PaySplitProperties props, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = props.admin().email();
        String password = props.admin().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        email = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            return;
        }
        Instant now = Instant.now(clock);
        User admin = new User(email, encoder.encode(password), "PaySplit", "Admin", Role.ADMIN,
                props.defaultTimezone(), props.defaultCurrency(), now);
        admin.markEmailVerified(now);
        users.save(admin);
        log.info("Admin account created");
    }
}
