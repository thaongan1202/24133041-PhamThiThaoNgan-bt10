package vn.iotstar.controllers;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.iotstar.entity.User;
import vn.iotstar.models.UserResponse;
import vn.iotstar.services.UserService;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public UserResponse authenticatedUser(@AuthenticationPrincipal User currentUser) {
        return UserResponse.from(currentUser);
    }

    @GetMapping({"", "/"})
    public List<UserResponse> allUsers() {
        return userService.allUsers();
    }
}
