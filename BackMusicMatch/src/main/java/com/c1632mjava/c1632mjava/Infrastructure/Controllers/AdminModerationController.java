package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.ModerationStatus;
import com.c1632mjava.c1632mjava.Domain.Services.MessageService;
import com.c1632mjava.c1632mjava.Domain.Services.ReportedMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("@ownershipSecurity.isAdmin(authentication)")
public class AdminModerationController {
    private final ReportedMessageService reportedMessageService;
    private final MessageService messageService;

    @GetMapping("/reported-messages")
    public ResponseEntity<Page<ReportedMessageReadDto>> reports(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(reportedMessageService.findAll(pageable));
    }

    @PutMapping("/reported-messages/{reportId}/status")
    public ResponseEntity<ReportedMessageReadDto> updateStatus(
            @PathVariable Long reportId,
            @RequestParam ModerationStatus status) {
        return ResponseEntity.ok(reportedMessageService.updateStatus(reportId, status));
    }

    @GetMapping("/chats/{chatId}/messages")
    public ResponseEntity<Page<MessageReadDto>> auditHistory(
            @PathVariable Long chatId,
            @PageableDefault(size = 30) Pageable pageable) {
        return ResponseEntity.ok(messageService.findByChatIdForAudit(chatId, pageable));
    }
}
