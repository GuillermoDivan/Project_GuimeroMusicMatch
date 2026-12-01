package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.application.helpers.account.PasswordRecoveryService;
import com.guimero.musicmatch.domain.dtos.PasswordResetConfirmRequest;
import com.guimero.musicmatch.domain.dtos.PasswordResetRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users/password")
@RequiredArgsConstructor
public class PasswordRecoveryController {
    private final PasswordRecoveryService passwordRecoveryService;

    @PostMapping("/forgot")
    public ResponseEntity<Void> request(@RequestBody @Valid PasswordResetRequest request,
                                       HttpServletRequest httpRequest) {
        passwordRecoveryService.request(request, httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset")
    public ResponseEntity<Void> reset(@RequestBody @Valid PasswordResetConfirmRequest request,
                                      HttpServletRequest httpRequest) {
        passwordRecoveryService.reset(request, httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}
