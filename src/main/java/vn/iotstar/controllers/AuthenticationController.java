package vn.iotstar.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.iotstar.entity.User;
import vn.iotstar.models.LoginResponse;
import vn.iotstar.models.LoginUserModel;
import vn.iotstar.models.MessageResponse;
import vn.iotstar.models.RefreshTokenRequest;
import vn.iotstar.models.RegisterUserModel;
import vn.iotstar.models.RevokeTokenRequest;
import vn.iotstar.models.TokenInfoResponse;
import vn.iotstar.models.UserResponse;
import vn.iotstar.services.AuthenticationService;
import vn.iotstar.services.TokenService;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final TokenService tokenService;

    @PostMapping("/signup")
    public UserResponse register(@Valid @RequestBody RegisterUserModel input) {
        return UserResponse.from(authenticationService.signup(input));
    }

    @PostMapping("/login")
    public LoginResponse authenticate(@Valid @RequestBody LoginUserModel input) {
        User authenticatedUser = authenticationService.authenticate(input);
        return tokenService.issueTokenPair(authenticatedUser);
    }

    @PostMapping("/refresh-token")
    public LoginResponse refreshToken(@Valid @RequestBody RefreshTokenRequest input) {
        return tokenService.refreshAccessToken(input.refreshToken());
    }

    @PostMapping("/revoke")
    public MessageResponse revokeToken(
        @AuthenticationPrincipal User currentUser,
        @RequestBody(required = false) RevokeTokenRequest input,
        HttpServletRequest request
    ) {
        String targetToken = input != null ? input.token() : null;
        Long tokenId = input != null ? input.tokenId() : null;
        if ((targetToken == null || targetToken.isBlank()) && tokenId == null) {
            targetToken = extractBearerToken(request);
        }
        return tokenService.revokeToken(currentUser, targetToken, tokenId);
    }

    @PostMapping("/revoke-all")
    public MessageResponse revokeAllTokens(@AuthenticationPrincipal User currentUser) {
        return tokenService.revokeAllUserTokens(currentUser);
    }

    @PostMapping("/logout")
    public MessageResponse logout(
        @AuthenticationPrincipal User currentUser,
        @RequestBody(required = false) RevokeTokenRequest input,
        HttpServletRequest request
    ) {
        String currentAccessToken = extractBearerToken(request);
        String refreshToken = input != null ? input.token() : null;
        return tokenService.logout(currentUser, currentAccessToken, refreshToken);
    }

    @GetMapping("/tokens")
    public List<TokenInfoResponse> listMyTokens(@AuthenticationPrincipal User currentUser) {
        return tokenService.getUserTokens(currentUser);
    }

    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }
}
