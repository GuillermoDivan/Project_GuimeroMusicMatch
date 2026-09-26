package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageCreateDto;
import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageReadDto;
import com.guimero.musicmatch.domain.services.ReportedMessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/reported-messages")
@RequiredArgsConstructor
public class ReportedMessageController {
    private final ReportedMessageService reportedMessageService;

    @PostMapping
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication)")
    public ResponseEntity<ReportedMessageReadDto> create(Authentication authentication,
                                                         @RequestBody @Valid ReportedMessageCreateDto dto){
        return ResponseEntity.status(HttpStatus.CREATED).body(
                this.reportedMessageService.create(dto, authentication.getName()));
    }
}
