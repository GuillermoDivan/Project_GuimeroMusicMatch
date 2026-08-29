package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Domain.Dtos.MatchPreferences.*;
import com.c1632mjava.c1632mjava.Domain.Services.MatchPreferencesService;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/preferences")
@RequiredArgsConstructor
public class MatchPreferencesController {

    private final MatchPreferencesService matchPreferencesService;

    @PostMapping("/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<MatchPreferencesReadDto> createMatchPreferences(@RequestBody @Valid
                                                                    MatchPreferencesCreateDto matchPreferencesCreateDto,
                                                                          @PathVariable Long userId){
        MatchPreferencesReadDto result = matchPreferencesService.createMatchPreferences(
                userId, matchPreferencesCreateDto);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #id)")
    public ResponseEntity<MatchPreferencesReadDto> findByUserId (@PathVariable Long id) {
        return ResponseEntity.ok(matchPreferencesService.findPreferencesByUserId(id));
    }

    @PutMapping
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #matchPreferencesUpdateDto.userId)")
    @Transactional
    public ResponseEntity<MatchPreferencesReadDto> updateMatchPreferences (
                                         @RequestBody @Valid
                                         MatchPreferencesUpdateDto matchPreferencesUpdateDto) {
        return ResponseEntity.ok(matchPreferencesService.
                updateMatchPreferences(matchPreferencesUpdateDto));
    }

    @DeleteMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #id)")
    @Transactional
    public ResponseEntity<Boolean> toggleMatchPreferences(@PathVariable Long id) {
        boolean toggleMatchPreferences = matchPreferencesService.toggleMatchPreferences(id);
        if (!toggleMatchPreferences) {
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.ok().build();
        }
    }
}
