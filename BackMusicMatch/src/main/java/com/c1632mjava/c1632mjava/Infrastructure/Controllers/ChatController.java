package com.c1632mjava.c1632mjava.Infrastructure.Controllers;
import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Services.ChatService;
import com.c1632mjava.c1632mjava.Domain.Services.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

@RequestMapping("/chats")
@RestController
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;
    private final MessageService messageService;

    @GetMapping("/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isChatParticipant(authentication, #id)")
    public ResponseEntity<ChatReadDto> findById(@PathVariable Long id){
        return ResponseEntity.ok(this.chatService.findById(id));
    }

    @GetMapping("/{id}/messages")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isChatParticipant(authentication, #id)")
    public ResponseEntity<Page<MessageReadDto>> findMessages(
            @PageableDefault(size = 30) Pageable paging,
            @PathVariable Long id) {
        return ResponseEntity.ok(messageService.findByChatId(id, paging));
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isChatParticipant(authentication, #id)")
    public ResponseEntity<Void> markRead(@PathVariable Long id, Authentication authentication) {
        messageService.markRead(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    public ResponseEntity<Page<ChatReadDto>> findAllByUserId(@PageableDefault(size = 10) Pageable paging,
                                                             @PathVariable Long userId){
        return ResponseEntity.ok(this.chatService.findAllByUserId(userId, paging));
    }

}
