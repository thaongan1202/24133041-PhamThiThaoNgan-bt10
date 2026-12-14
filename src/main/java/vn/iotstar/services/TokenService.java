package vn.iotstar.services;

import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.iotstar.entity.Token;
import vn.iotstar.entity.TokenType;
import vn.iotstar.entity.User;
import vn.iotstar.models.LoginResponse;
import vn.iotstar.models.MessageResponse;
import vn.iotstar.models.TokenInfoResponse;
import vn.iotstar.repository.TokenRepository;
import vn.iotstar.services.JwtService.GeneratedToken;

@Service
@RequiredArgsConstructor
public class TokenService {

    private final TokenRepository tokenRepository;
    private final JwtService jwtService;

    @Transactional
    public LoginResponse issueTokenPair(User user) {
        GeneratedToken access = jwtService.generateAccessToken(user);
        GeneratedToken refresh = jwtService.generateRefreshToken(user);

        saveToken(user, access);
        saveToken(user, refresh);

        return new LoginResponse(
            access.token(),
            refresh.token(),
            "Bearer",
            jwtService.getExpirationTime(),
            jwtService.getRefreshExpirationTime()
        );
    }

    @Transactional(readOnly = true)
    public boolean isAccessTokenValidInDb(String rawToken) {
        return tokenRepository.findByToken(rawToken)
            .map(token -> token.getTokenType() == TokenType.ACCESS && token.isActive())
            .orElse(false);
    }

    @Transactional
    public LoginResponse refreshAccessToken(String rawRefreshToken) {
        JWTClaimsSet claims = jwtService.parseAndValidate(rawRefreshToken, TokenType.REFRESH);
        Token storedToken = tokenRepository.findByToken(rawRefreshToken)
            .orElseThrow(() -> new BadCredentialsException("Refresh token không tồn tại trong cơ sở dữ liệu."));

        if (storedToken.getTokenType() != TokenType.REFRESH || !storedToken.isActive()) {
            throw new BadCredentialsException("Refresh token đã bị thu hồi hoặc đã hết hạn.");
        }

        User user = storedToken.getUser();
        if (!user.getEmail().equals(claims.getSubject())) {
            throw new BadCredentialsException("Refresh token không khớp chủ sở hữu.");
        }
        if (!user.isEnabled() || !user.isAccountNonLocked()) {
            throw new LockedException("Tài khoản đã bị khóa.");
        }

        // Refresh token rotation: thu hồi refresh token cũ sau khi sử dụng
        storedToken.revoke(Instant.now());
        tokenRepository.save(storedToken);

        return issueTokenPair(user);
    }

    @Transactional
    public MessageResponse revokeToken(User currentUser, String targetToken, Long tokenId) {
        Token token;
        if (tokenId != null) {
            token = tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy token."));
        } else if (targetToken != null && !targetToken.isBlank()) {
            token = tokenRepository.findByToken(targetToken.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy token trong cơ sở dữ liệu."));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng cung cấp token hoặc tokenId cần thu hồi.");
        }

        if (!token.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Bạn không có quyền thu hồi token của người dùng khác.");
        }

        if (token.isRevoked()) {
            return new MessageResponse("Token đã được thu hồi trước đó.", 0);
        }

        token.revoke(Instant.now());
        tokenRepository.save(token);
        return new MessageResponse("Thu hồi token thành công.", 1);
    }

    @Transactional
    public MessageResponse revokeAllUserTokens(User currentUser) {
        List<Token> activeTokens = tokenRepository.findAllByUserIdAndRevokedFalseAndExpiredFalse(currentUser.getId());
        if (activeTokens.isEmpty()) {
            return new MessageResponse("Không có token đang hoạt động nào để thu hồi.", 0);
        }
        Instant now = Instant.now();
        activeTokens.forEach(token -> token.revoke(now));
        tokenRepository.saveAll(activeTokens);
        return new MessageResponse("Đã thu hồi toàn bộ token đang hoạt động.", activeTokens.size());
    }

    @Transactional
    public MessageResponse logout(User currentUser, String currentAccessToken, String refreshToken) {
        Instant now = Instant.now();
        int count = 0;

        if (refreshToken != null && !refreshToken.isBlank()) {
            if (currentAccessToken != null && !currentAccessToken.isBlank()) {
                count += revokeIfOwned(currentUser, currentAccessToken, now);
            }
            count += revokeIfOwned(currentUser, refreshToken.trim(), now);
            return new MessageResponse("Đăng xuất thành công và đã thu hồi phiên làm việc.", count);
        }

        List<Token> activeTokens = tokenRepository.findAllByUserIdAndRevokedFalseAndExpiredFalse(currentUser.getId());
        for (Token token : activeTokens) {
            token.revoke(now);
            count++;
        }
        if (!activeTokens.isEmpty()) {
            tokenRepository.saveAll(activeTokens);
        }
        return new MessageResponse("Đăng xuất thành công và đã thu hồi các token.", count);
    }

    @Transactional(readOnly = true)
    public List<TokenInfoResponse> getUserTokens(User currentUser) {
        return tokenRepository.findAllByUserIdOrderByCreatedAtDesc(currentUser.getId())
            .stream()
            .map(TokenInfoResponse::from)
            .toList();
    }

    private int revokeIfOwned(User currentUser, String rawToken, Instant now) {
        return tokenRepository.findByToken(rawToken)
            .filter(t -> t.getUser().getId().equals(currentUser.getId()) && !t.isRevoked())
            .map(t -> {
                t.revoke(now);
                tokenRepository.save(t);
                return 1;
            })
            .orElse(0);
    }

    private void saveToken(User user, GeneratedToken generated) {
        Token entity = new Token();
        entity.setJti(generated.jti());
        entity.setToken(generated.token());
        entity.setTokenType(generated.tokenType());
        entity.setRevoked(false);
        entity.setExpired(false);
        entity.setExpiresAt(generated.expiresAt());
        entity.setUser(user);
        tokenRepository.save(entity);
    }
}
