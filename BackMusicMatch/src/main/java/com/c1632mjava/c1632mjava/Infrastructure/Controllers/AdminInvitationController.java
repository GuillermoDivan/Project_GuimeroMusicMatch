package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Application.Services.AdminInvitationService;
import com.c1632mjava.c1632mjava.Domain.Dtos.AdminInvitationRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/invitations")
@RequiredArgsConstructor
@PreAuthorize("@ownershipSecurity.isAdmin(authentication)")
public class AdminInvitationController {
    private final AdminInvitationService invitationService;

    @PostMapping
    public ResponseEntity<Void> invite(@RequestBody @Valid AdminInvitationRequest request,
                                       Authentication authentication,
                                       HttpServletRequest httpRequest) {
        invitationService.invite(request, authentication.getName(), httpRequest.getRemoteAddr());
        return ResponseEntity.accepted().build();
    }
}
