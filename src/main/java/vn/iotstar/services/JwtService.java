package vn.iotstar.services;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import vn.iotstar.entity.TokenType;

@Service
public class JwtService {

    public record GeneratedToken(String token, String jti, Instant expiresAt, TokenType tokenType) {}

    private final byte[] signingKey;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtService(
        @Value("${security.jwt.secret-key}") String secret,
        @Value("${security.jwt.expiration-time}") long accessExpirationMs,
        @Value("${security.jwt.refresh-expiration-time}") long refreshExpirationMs
    ) {
        this.signingKey = Base64.getDecoder().decode(secret);
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
        if (this.signingKey.length < 32 || accessExpirationMs <= 0 || refreshExpirationMs <= 0) {
            throw new IllegalArgumentException("JWT cần khóa ít nhất 32 byte và thời hạn hợp lệ.");
        }
    }

    public long getExpirationTime() {
        return accessExpirationMs;
    }

    public long getRefreshExpirationTime() {
        return refreshExpirationMs;
    }

    public GeneratedToken generateAccessToken(UserDetails user) {
        return buildToken(user, accessExpirationMs, TokenType.ACCESS);
    }

    public GeneratedToken generateRefreshToken(UserDetails user) {
        return buildToken(user, refreshExpirationMs, TokenType.REFRESH);
    }

    public String generateToken(UserDetails user) {
        return generateAccessToken(user).token();
    }

    private GeneratedToken buildToken(UserDetails user, long expirationMs, TokenType tokenType) {
        try {
            Instant now = Instant.now();
            Instant expiresAt = now.plusMillis(expirationMs);
            String jti = UUID.randomUUID().toString();

            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .jwtID(jti)
                .subject(user.getUsername())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .claim("token_type", tokenType.name())
                .build();

            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.HS256)
                .type(JOSEObjectType.JWT)
                .build();

            SignedJWT signedJwt = new SignedJWT(header, claims);
            signedJwt.sign(new MACSigner(signingKey));
            return new GeneratedToken(signedJwt.serialize(), jti, expiresAt, tokenType);
        } catch (JOSEException e) {
            throw new IllegalStateException("Không thể tạo JWT bằng Nimbus.", e);
        }
    }

    public JWTClaimsSet parseAndValidate(String token, TokenType expectedType) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(new MACVerifier(signingKey))) {
                throw new BadCredentialsException("Chữ ký JWT không hợp lệ.");
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date now = new Date();
            if (claims.getExpirationTime() == null || !claims.getExpirationTime().after(now)) {
                throw new BadCredentialsException("JWT đã hết hạn hoặc thiếu thời hạn.");
            }
            if (claims.getNotBeforeTime() != null && claims.getNotBeforeTime().after(now)) {
                throw new BadCredentialsException("JWT chưa có hiệu lực.");
            }
            if (claims.getSubject() == null || claims.getSubject().isBlank()) {
                throw new BadCredentialsException("JWT thiếu subject.");
            }
            if (expectedType != null) {
                Object typeClaim = claims.getClaim("token_type");
                if (typeClaim == null || !expectedType.name().equals(typeClaim.toString())) {
                    throw new BadCredentialsException("Loại token không hợp lệ.");
                }
            }
            return claims;
        } catch (ParseException | JOSEException e) {
            throw new BadCredentialsException("JWT không hợp lệ.", e);
        }
    }

    public String extractUsername(String token) {
        return parseAndValidate(token, TokenType.ACCESS).getSubject();
    }

    public boolean isTokenValid(String token, UserDetails user) {
        return extractUsername(token).equals(user.getUsername());
    }
}
