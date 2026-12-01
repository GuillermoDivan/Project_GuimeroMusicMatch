package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.application.helpers.account.AdminInvitationService;
import com.guimero.musicmatch.domain.dtos.AdminInvitationAcceptRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/invitations")
@RequiredArgsConstructor
public class AdminInvitationAcceptanceController {
    private final AdminInvitationService invitationService;

    @PostMapping("/accept")
    public ResponseEntity<Void> accept(@RequestBody @Valid AdminInvitationAcceptRequest request,
                                       HttpServletRequest httpRequest) {
        invitationService.accept(request, httpRequest.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }
}
