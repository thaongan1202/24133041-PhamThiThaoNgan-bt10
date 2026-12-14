package vn.iotstar;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.util.JSONObjectUtils;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import vn.iotstar.entity.TokenType;
import vn.iotstar.repository.TokenRepository;
import vn.iotstar.repository.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
class JwtFlowIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FilterChainProxy securityFilterChain;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters(securityFilterChain)
            .build();
        tokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    private void signup(String email, String fullName) throws Exception {
        mvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"email\":\"%s\",\"password\":\"123456\",\"fullName\":\"%s\"}", email, fullName)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.images").value("/images/avatar.svg"));
    }

    private Map<String, Object> login(String email) throws Exception {
        String json = mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"email\":\"%s\",\"password\":\"123456\"}", email)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(3600000))
            .andExpect(jsonPath("$.refreshExpiresIn").value(604800000))
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return JSONObjectUtils.parse(json);
    }

    private String customToken(String subject, Date exp, JWSAlgorithm alg, byte[] key, String tokenType) throws Exception {
        var builder = new JWTClaimsSet.Builder()
            .jwtID(UUID.randomUUID().toString())
            .subject(subject)
            .issueTime(new Date());
        if (exp != null) {
            builder.expirationTime(exp);
        }
        if (tokenType != null) {
            builder.claim("token_type", tokenType);
        }
        SignedJWT jwt = new SignedJWT(new JWSHeader(alg), builder.build());
        jwt.sign(new MACSigner(key));
        return jwt.serialize();
    }

    @Test
    void fullFlowAndNoSession() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");
        var user = userRepository.findByEmail("ngan@example.com").orElseThrow();
        assertTrue(passwordEncoder.matches("123456", user.getPassword()));
        assertNotEquals("123456", user.getPassword());

        Map<String, Object> loginRes = login("ngan@example.com");
        String accessToken = (String) loginRes.get("token");
        String refreshToken = (String) loginRes.get("refreshToken");

        SignedJWT parsedAccess = SignedJWT.parse(accessToken);
        assertEquals(JWSAlgorithm.HS256, parsedAccess.getHeader().getAlgorithm());
        assertEquals("ACCESS", parsedAccess.getJWTClaimsSet().getClaim("token_type"));
        assertEquals(3600000L,
            parsedAccess.getJWTClaimsSet().getExpirationTime().getTime()
                - parsedAccess.getJWTClaimsSet().getIssueTime().getTime());

        SignedJWT parsedRefresh = SignedJWT.parse(refreshToken);
        assertEquals("REFRESH", parsedRefresh.getJWTClaimsSet().getClaim("token_type"));

        var savedTokens = tokenRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId());
        assertEquals(2, savedTokens.size());
        assertTrue(savedTokens.stream().anyMatch(t -> t.getTokenType() == TokenType.ACCESS && t.isActive()));
        assertTrue(savedTokens.stream().anyMatch(t -> t.getTokenType() == TokenType.REFRESH && t.isActive()));

        mvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Phạm Thị Thảo Ngân"))
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(cookie().doesNotExist("JSESSIONID"));

        for (String path : List.of("/users", "/users/")) {
            mvc.perform(get(path).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("ngan@example.com"));
        }

        mvc.perform(get("/auth/tokens").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenRotationAndRejection() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");
        Map<String, Object> loginRes = login("ngan@example.com");
        String access1 = (String) loginRes.get("token");
        String refresh1 = (String) loginRes.get("refreshToken");

        // Refresh token không thể dùng làm Bearer access token
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + refresh1))
            .andExpect(status().isUnauthorized());

        String refreshJson = mvc.perform(post("/auth/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();

        Map<String, Object> refreshed = JSONObjectUtils.parse(refreshJson);
        String access2 = (String) refreshed.get("token");
        String refresh2 = (String) refreshed.get("refreshToken");

        assertNotEquals(access1, access2);
        assertNotEquals(refresh1, refresh2);

        // Refresh token cũ đã bị thu hồi trong DB -> dùng lại phải báo 401
        assertTrue(tokenRepository.findByToken(refresh1).orElseThrow().isRevoked());
        mvc.perform(post("/auth/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
            .andExpect(status().isUnauthorized());

        // Access token mới hoạt động bình thường
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access2))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("ngan@example.com"));
    }

    @Test
    void revokeTokenAndLogoutInDatabase() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");
        Map<String, Object> loginRes = login("ngan@example.com");
        String access1 = (String) loginRes.get("token");
        String refresh1 = (String) loginRes.get("refreshToken");

        // Thu hồi Access Token hiện tại
        mvc.perform(post("/auth/revoke")
                .header("Authorization", "Bearer " + access1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + access1 + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.affectedCount").value(1));

        // Gọi lại API bằng Access Token đã thu hồi -> 401
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access1))
            .andExpect(status().isUnauthorized());

        // Refresh Token vẫn hợp lệ để cấp cặp token mới
        String refreshJson = mvc.perform(post("/auth/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh1 + "\"}"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
        Map<String, Object> refreshed = JSONObjectUtils.parse(refreshJson);
        String access2 = (String) refreshed.get("token");
        String refresh2 = (String) refreshed.get("refreshToken");

        // Đăng xuất -> thu hồi cả access2 và refresh2
        mvc.perform(post("/auth/logout")
                .header("Authorization", "Bearer " + access2)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + refresh2 + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.affectedCount").value(2));

        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access2))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh2 + "\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void revokeAllAndCrossUserProtection() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");
        signup("other@example.com", "Người Dùng Khác");

        Map<String, Object> nganLogin = login("ngan@example.com");
        String nganAccess = (String) nganLogin.get("token");
        Map<String, Object> otherLogin = login("other@example.com");
        String otherAccess = (String) otherLogin.get("token");

        Long nganTokenId = tokenRepository.findByToken(nganAccess).orElseThrow().getId();

        // Người dùng khác không thể thu hồi token của Ngân
        mvc.perform(post("/auth/revoke")
                .header("Authorization", "Bearer " + otherAccess)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"tokenId\":" + nganTokenId + "}"))
            .andExpect(status().isForbidden());

        // Ngân thu hồi toàn bộ token của mình
        mvc.perform(post("/auth/revoke-all")
                .header("Authorization", "Bearer " + nganAccess))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.affectedCount").value(2));

        mvc.perform(get("/users/me").header("Authorization", "Bearer " + nganAccess))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + otherAccess))
            .andExpect(status().isOk());
    }

    @Test
    void duplicateAndValidation() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");

        mvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ngan@example.com\",\"password\":\"123456\",\"fullName\":\"Ngân\"}"))
            .andExpect(status().isConflict());

        mvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"bad\",\"password\":\"1\",\"fullName\":\"\"}"))
            .andExpect(status().isBadRequest());

        mvc.perform(post("/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void invalidLoginAndDisabledAccount() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");

        mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ngan@example.com\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());

        Map<String, Object> loginRes = login("ngan@example.com");
        String token = (String) loginRes.get("token");
        String refresh = (String) loginRes.get("refreshToken");

        var user = userRepository.findByEmail("ngan@example.com").orElseThrow();
        user.setEnabled(false);
        userRepository.saveAndFlush(user);

        mvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ngan@example.com\",\"password\":\"123456\"}"))
            .andExpect(status().isForbidden());

        mvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());

        mvc.perform(post("/auth/refresh-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refresh + "\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void invalidTokensAre401() throws Exception {
        signup("ngan@example.com", "Phạm Thị Thảo Ngân");
        byte[] key = new byte[32];
        byte[] wrongKey = new byte[32];
        Arrays.fill(wrongKey, (byte) 1);

        List<String> invalidTokens = List.of(
            "nonsense",
            customToken("ngan@example.com", Date.from(Instant.now().minusSeconds(5)), JWSAlgorithm.HS256, key, "ACCESS"),
            customToken("ngan@example.com", null, JWSAlgorithm.HS256, key, "ACCESS"),
            customToken("unknown@example.com", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS256, key, "ACCESS"),
            customToken("ngan@example.com", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS256, wrongKey, "ACCESS"),
            customToken("ngan@example.com", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS512, new byte[64], "ACCESS"),
            customToken("", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS256, key, "ACCESS"),
            customToken("ngan@example.com", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS256, key, null),
            // Chữ ký đúng nhưng chưa từng được cấp và lưu trong DB
            customToken("ngan@example.com", Date.from(Instant.now().plusSeconds(60)), JWSAlgorithm.HS256, key, "ACCESS")
        );

        for (String invalid : invalidTokens) {
            mvc.perform(get("/users/me").header("Authorization", "Bearer " + invalid))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        }

        mvc.perform(get("/users/me").header("Authorization", "Basic abc"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void publicViewsAndAssets() throws Exception {
        for (String path : List.of("/login", "/user/profile", "/js/mainjs.js", "/css/app.css", "/images/avatar.svg")) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
        mvc.perform(get("/"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login"));
    }
}
