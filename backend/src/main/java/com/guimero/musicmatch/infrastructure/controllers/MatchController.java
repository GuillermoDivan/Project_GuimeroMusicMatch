package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.services.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/matches")
@RequiredArgsConstructor
@PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication)")
public class MatchController {
    private final MatchService matchService;

    @GetMapping("/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication) && @ownershipSecurity.isMatchParticipant(authentication, #id)")
    public ResponseEntity<MatchReadDto> findMatchById(@PathVariable Long id){
        return ResponseEntity.ok(this.matchService.findMatchById(id));
    }

    @GetMapping("users/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")

    public ResponseEntity<Page<MatchReadDto>> findAllMatchesByUserId(@PageableDefault(size = 10) Pageable paging,
                                                                     @PathVariable Long userId){
        return ResponseEntity.ok(this.matchService.findAllMatchesByUserId(userId, paging));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication) && @ownershipSecurity.isMatchParticipant(authentication, #id)")
    public ResponseEntity<Void> deleteMatch(@PathVariable Long id){
        this.matchService.deleteMatch(id);
        return ResponseEntity.noContent().build();
    }

}
