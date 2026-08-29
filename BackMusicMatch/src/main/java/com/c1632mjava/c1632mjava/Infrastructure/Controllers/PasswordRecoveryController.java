package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Application.Services.PasswordRecoveryService;
import com.c1632mjava.c1632mjava.Domain.Dtos.PasswordResetConfirmRequest;
import com.c1632mjava.c1632mjava.Domain.Dtos.PasswordResetRequest;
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
