package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.infrastructure.security.SpotifyLinkIntentService;
import com.guimero.musicmatch.application.helpers.profile.ProfileImageService;
import com.guimero.musicmatch.application.helpers.account.AccountReactivationService;
import com.guimero.musicmatch.infrastructure.auth.AuthService;
import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.dtos.AuthResponse;
import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.dtos.LoginRequestDto;
import com.guimero.musicmatch.domain.dtos.RegistrationResponse;
import com.guimero.musicmatch.domain.dtos.RefreshTokenRequest;
import com.guimero.musicmatch.domain.dtos.SpotifyLinkResponse;
import com.guimero.musicmatch.domain.dtos.user.UserCreateDto;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserUpdateDto;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.services.UserAccountService;
import com.guimero.musicmatch.domain.services.UserProfileService;
import com.guimero.musicmatch.domain.services.UserRelationshipService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserProfileService userProfileService;
    private final UserAccountService userAccountService;
    private final UserRelationshipService userRelationshipService;
    private final AuthService authService;
    private final SpotifyLinkIntentService spotifyLinkIntentService;
    private final ProfileImageService profileImageService;
    private final AccountReactivationService accountReactivationService;

    @Value("${app.reactivation.success-url:http://localhost:4200/auth/login?reactivated=true}")
    private String reactivationSuccessUrl;

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> registerUser(@RequestBody @Valid
                                                              UserCreateDto userCreateDto,
                                                              HttpServletRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(userCreateDto, requestKey(request)));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> loginUser(@RequestBody @Valid LoginRequestDto data, HttpServletRequest request){
        return ResponseEntity.ok(authService.login(data, requestKey(request)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody @Valid RefreshTokenRequest data, HttpServletRequest request) {
        return ResponseEntity.ok(authService.refresh(data.refresh(), requestKey(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody @Valid RefreshTokenRequest data) {
        authService.logout(data.refresh());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/spotify/link")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication)")
    public ResponseEntity<SpotifyLinkResponse> linkSpotify(Authentication authentication,
                                                           HttpServletResponse response) {
        User user = (User) authentication.getPrincipal();
        spotifyLinkIntentService.issue(user.getUserId(), response);
        return ResponseEntity.ok(new SpotifyLinkResponse("/oauth2/authorization/spotify?mode=link"));
    }

    @PostMapping("/likedartists/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<UserReadDto> addLikedArtistToUser(@PathVariable
                                                                Long userId,
                                                    @RequestBody @Valid List<ArtistDto> artistDtoList){
        return ResponseEntity.ok(userProfileService.addLikedArtistToUser(artistDtoList, userId));
    }

    @PostMapping("/likedgenres/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<UserReadDto> addLikedGenreToUser(@PathVariable
                                                               Long userId,
                                                    @RequestBody @Valid List<GenreDto> genreDtoList){
        return ResponseEntity.ok(userProfileService.addLikedGenreToUser(genreDtoList, userId));
    }

    @GetMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #id)")
    public ResponseEntity<UserReadDto> findById (@PathVariable Long id) {
        return ResponseEntity.ok(userProfileService.findUserById(id));
    }

    @PutMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #id) && #id.equals(#userUpdateDto.userId)")
    @Transactional
    public ResponseEntity<UserReadDto> updateUser (@PathVariable("id") Long id,
                                                   @RequestBody @Valid
                                                   UserUpdateDto userUpdateDto) {
        return ResponseEntity.ok(userProfileService.updateUser(userUpdateDto));
    }

    @PostMapping("/{userId}/photo")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    public ResponseEntity<UserReadDto> uploadPhoto(@PathVariable Long userId,
                                                   @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(profileImageService.replace(userId, file));
    }

    @DeleteMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #id)")
    @Transactional
    public ResponseEntity<Boolean> toggleUser(@PathVariable Long id) {
        boolean toggledUser = userAccountService.toggleUser(id);
        if (!toggledUser) {
            accountReactivationService.issue(id);
        }
        if (!toggledUser) {
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.ok().build();
        }
    }

    @GetMapping("/reactivate")
    public void reactivate(@RequestParam String token, HttpServletResponse response) throws IOException {
        accountReactivationService.reactivate(token);
        response.sendRedirect(reactivationSuccessUrl);
    }

    private String requestKey(HttpServletRequest request) {
        return request == null ? "local" : request.getRemoteAddr();
    }

    @DeleteMapping("/{banningId}/ban/{matchId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #banningId)")
    @Transactional
    public ResponseEntity<?> banUser (@PathVariable Long banningId,
                                            @PathVariable Long matchId){
        boolean result = userRelationshipService.banUser(banningId, matchId);
        if (result) { return ResponseEntity.noContent().build(); }
        else return ResponseEntity.badRequest().body(java.util.Map.of("message", "No pudimos bloquear a esta persona. Inténtalo de nuevo."));
    }

    @GetMapping("/bannedlist/{userId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #userId)")
    public ResponseEntity<List<UserReadDto>> readAllBannedByUserId(@PathVariable Long userId){
        List<UserReadDto> bannedList = userRelationshipService.findAllBannedByUserId(userId);
        return ResponseEntity.ok(bannedList);
    }

    @PutMapping("/{banningId}/unban/{unbannedUserId}")
    @PreAuthorize("@ownershipSecurity.isRegularUser(authentication) && @ownershipSecurity.isUserOwner(authentication, #banningId)")
    @Transactional
    public ResponseEntity<?> unbanUser (@PathVariable Long banningId,
                                              @PathVariable Long unbannedUserId) {
        boolean result = userRelationshipService.unbanUser(banningId, unbannedUserId);
        if (result) { return ResponseEntity.ok().build(); }
        else return ResponseEntity.badRequest().body(java.util.Map.of("message", "No pudimos desbloquear a esta persona. Inténtalo de nuevo."));
    }
}
