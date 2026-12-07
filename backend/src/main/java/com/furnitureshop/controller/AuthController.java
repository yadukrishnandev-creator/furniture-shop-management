package com.furnitureshop.user;

import com.furnitureshop.branch.Branch;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;

    public AuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public AuthUserResponse getCurrentUser(
            Authentication authentication
    ) {

        User user = userRepository
                .findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "User not found"
                        )
                );

        Branch branch = user.getBranch();

        return new AuthUserResponse(
                user.getId(),
                user.getUsername(),
                user.getUsername(),
                "",
                user.getRole(),
                branch != null ? branch.getId() : null,
                branch != null ? branch.getName() : null,
                user.isActive()
        );
    }
}