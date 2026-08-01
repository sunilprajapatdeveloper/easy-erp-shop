package nextpos.app.nextpos.security.onboarding;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.time.ZoneId;
import java.util.UUID;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;

@Service
public class OnboardingTokenService {

    private static final String PURPOSE = "company-onboarding";
    private final SecretKey key;
    private final long expirationMs;
    private final OnboardingSessionRepository sessionRepository;

    public OnboardingTokenService(
            @Value("${jwt.secret}") String secret,
            @Value("${onboarding.token.expiration-ms:1800000}") long expirationMs,
            OnboardingSessionRepository sessionRepository) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.sessionRepository = sessionRepository;
    }

    public String issue(OnboardingSession session) {
        if (session.getState() != OnboardingState.EMAIL_VERIFIED || session.getVerifiedAt() == null) {
            throw new BadCredentialsException("Onboarding email is not verified");
        }
        Date now = new Date();
        Date sessionExpiry = Date.from(session.getExpiresAt().atZone(ZoneId.systemDefault()).toInstant());
        Date tokenExpiry = new Date(Math.min(now.getTime() + expirationMs, sessionExpiry.getTime()));
        return Jwts.builder()
                .setSubject(session.getPublicId().toString())
                .claim("purpose", PURPOSE)
                .claim("verificationPurpose", session.getVerificationPurpose().name())
                .claim("email", session.getNormalizedEmail())
                .claim("nonce", session.getTokenNonce().toString())
                .claim("tokenVersion", session.getTokenVersion())
                .setIssuedAt(now)
                .setExpiration(tokenExpiry)
                .signWith(key)
                .compact();
    }

    @Transactional(readOnly = true)
    public OnboardingContext verify(String token) {
        try {
            Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                    .parseClaimsJws(token).getBody();
            if (!PURPOSE.equals(claims.get("purpose", String.class))) {
                throw new BadCredentialsException("Invalid onboarding context");
            }
            UUID sessionId = UUID.fromString(claims.getSubject());
            OnboardingSession session = sessionRepository.findByPublicId(sessionId)
                    .orElseThrow(() -> new BadCredentialsException("Invalid onboarding context"));
            String email = claims.get("email", String.class);
            UUID nonce = UUID.fromString(claims.get("nonce", String.class));
            Integer tokenVersion = claims.get("tokenVersion", Integer.class);
            VerificationType purpose = VerificationType.valueOf(claims.get("verificationPurpose", String.class));
            if (session.getState() != OnboardingState.EMAIL_VERIFIED
                    || session.getExpiresAt().isBefore(java.time.LocalDateTime.now())
                    || !session.getNormalizedEmail().equals(email)
                    || session.getVerificationPurpose() != purpose
                    || !session.getTokenNonce().equals(nonce)
                    || !session.getTokenVersion().equals(tokenVersion)) {
                throw new BadCredentialsException("Invalid onboarding context");
            }
            return new OnboardingContext(sessionId, email, purpose, nonce, tokenVersion, session.getCompanyId());
        } catch (RuntimeException exception) {
            throw new BadCredentialsException("Invalid or expired onboarding context", exception);
        }
    }
}
