package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.services.MatchAlgorithmService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/generatematches")
@RequiredArgsConstructor
@PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication)")
public class MatchAlgorithmController {

    public final MatchAlgorithmService matchAlgorithmService;

    @PostMapping("/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.hasLinkedSpotify(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<List<MatchReadDto>> generateMatchAlgorithm(
                                   @PathVariable Long userId) {
        List<MatchReadDto> result = matchAlgorithmService.generateAlgorithm(userId);
        return ResponseEntity.ok(result);
    }

}
