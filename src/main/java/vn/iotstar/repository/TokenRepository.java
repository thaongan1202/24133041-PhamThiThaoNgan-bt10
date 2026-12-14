package vn.iotstar.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.iotstar.entity.Token;
import vn.iotstar.entity.TokenType;

public interface TokenRepository extends JpaRepository<Token, Long> {
    Optional<Token> findByToken(String token);
    Optional<Token> findByJti(String jti);
    List<Token> findAllByUserIdOrderByCreatedAtDesc(Integer userId);
    List<Token> findAllByUserIdAndRevokedFalseAndExpiredFalse(Integer userId);
    List<Token> findAllByUserIdAndTokenTypeAndRevokedFalseAndExpiredFalse(Integer userId, TokenType tokenType);
}
