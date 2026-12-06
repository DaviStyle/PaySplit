package com.paysplit.auth;

import com.paysplit.config.PaySplitProperties;
import com.paysplit.security.DataProtector;
import com.paysplit.user.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

/**
 * Issues a short-lived JWT access token (15 min) and a long-lived, rotating, hashed refresh token.
 * If a stolen access token leaks it expires quickly; refresh tokens can be revoked server-side.
 */
@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final RefreshTokenRepository refreshTokens;
    private final DataProtector protector;
    private final PaySplitProperties props;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TokenService(JwtEncoder encoder, RefreshTokenRepository refreshTokens, DataProtector protector,
                        PaySplitProperties props, Clock clock) {
        this.encoder = encoder;
        this.refreshTokens = refreshTokens;
        this.protector = protector;
        this.props = props;
        this.clock = clock;
    }

    @Transactional
    public AuthDtos.TokenResponse issue(User user) {
        Instant now = Instant.now(clock);
        Instant exp = now.plus(props.auth().accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("paysplit")
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(exp)
                .claim("roles", List.of(user.getRole().name()))
                .build();
        String access = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        refreshTokens.save(new RefreshToken(user.getId(), protector.hmac(refresh),
                now.plus(props.auth().refreshTokenTtl()), now));

        return new AuthDtos.TokenResponse("Bearer", access, props.auth().accessTokenTtl().toSeconds(), refresh,
                user.isEmailVerified());
    }

    String hash(String refreshToken) {
        return protector.hmac(refreshToken);
    }
}
