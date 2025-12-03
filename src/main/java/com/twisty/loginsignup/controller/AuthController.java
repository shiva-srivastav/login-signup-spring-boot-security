package com.twisty.loginsignup.web;

import com.twisty.loginsignup.model.User;
import com.twisty.loginsignup.service.UserService;
import com.twisty.loginsignup.dto.SignupRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody SignupRequest request) {
        User created = userService.registerUser(request);
        return ResponseEntity.ok("User registered: " + created.getUsername());
    }
}
