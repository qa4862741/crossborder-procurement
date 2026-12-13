package com.crossborder.procurement.web;

import com.crossborder.procurement.service.AuthService;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.web.dto.AuthDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    public AuthDtos.LoginResponse register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/me")
    public AuthDtos.MeResponse me() {
        return authService.me(currentUser.require());
    }

    @PutMapping("/me")
    public AuthDtos.MeResponse updateProfile(
            @Valid @RequestBody AuthDtos.UpdateProfileRequest request) {
        return authService.updateProfile(currentUser.require(), request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        // Stateless JWT: the client discards the token. Kept for explicit UX.
        currentUser.require();
        return ResponseEntity.noContent().build();
    }
}
