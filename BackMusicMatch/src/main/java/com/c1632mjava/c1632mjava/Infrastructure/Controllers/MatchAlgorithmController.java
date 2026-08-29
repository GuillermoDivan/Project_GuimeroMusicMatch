package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Domain.Dtos.Match.MatchReadDto;
import com.c1632mjava.c1632mjava.Domain.Services.MatchAlgorithmService;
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
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<List<MatchReadDto>> generateMatchAlgorithm(
                                   @PathVariable Long userId) {
        List<MatchReadDto> result = matchAlgorithmService.generateAlgorithm(userId);
        return ResponseEntity.ok(result);
    }

}
