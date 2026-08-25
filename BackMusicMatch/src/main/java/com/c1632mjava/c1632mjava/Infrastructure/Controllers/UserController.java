package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Application.Security.SpotifyLinkIntentService;
import com.c1632mjava.c1632mjava.Application.Services.ProfileImageService;
import com.c1632mjava.c1632mjava.Application.Validations.AuthService;
import com.c1632mjava.c1632mjava.Domain.Dtos.ArtistDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.AuthResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.GenreDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.LoginDTO;
import com.c1632mjava.c1632mjava.Domain.Dtos.RegistrationResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.SpotifyLinkResponse;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserUpdateDto;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final SpotifyLinkIntentService spotifyLinkIntentService;
    private final ProfileImageService profileImageService;

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> registerUser(@RequestBody @Valid
                                                              UserCreateDto userCreateDto){
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(userCreateDto));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> loginUser(@RequestBody @Valid LoginDTO data){
        return ResponseEntity.ok(authService.login(data));
    }

    @PostMapping("/spotify/link")
    public ResponseEntity<SpotifyLinkResponse> linkSpotify(Authentication authentication,
                                                           HttpServletResponse response) {
        User user = (User) authentication.getPrincipal();
        spotifyLinkIntentService.issue(user.getUserId(), response);
        return ResponseEntity.ok(new SpotifyLinkResponse("/oauth2/authorization/spotify?mode=link"));
    }

    @PostMapping("/likedartists/{userId}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<UserReadDto> addLikedArtistToUser(@PathVariable
                                                                Long userId,
                                                    @RequestBody @Valid List<ArtistDto> artistDtoList){
        return ResponseEntity.ok(userService.addLikedArtistToUser(artistDtoList, userId));
    }

    @PostMapping("/likedgenres/{userId}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #userId)")
    @Transactional
    public ResponseEntity<UserReadDto> addLikedGenreToUser(@PathVariable
                                                               Long userId,
                                                    @RequestBody @Valid List<GenreDto> genreDtoList){
        return ResponseEntity.ok(userService.addLikedGenreToUser(genreDtoList, userId));
    }

    @GetMapping("/all")
    public ResponseEntity<Page<UserReadDto>> findUserList (@PageableDefault(size = 10)
                                                           Pageable paging) {
        return ResponseEntity.ok(userService.findAllUsers(true, paging));
    }

    @GetMapping("/id/{id}")
    public ResponseEntity<UserReadDto> findById (@PathVariable Long id) {
        return ResponseEntity.ok(userService.findUserById(id));
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<UserReadDto> findByEmail (@PathVariable String email) {
        return ResponseEntity.ok(userService.findUserByEmail(email));
    }

    @PutMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #id) && #id == #userUpdateDto.userId")
    @Transactional
    public ResponseEntity<UserReadDto> updateUser (@PathVariable("id") Long id,
                                                   @RequestBody @Valid
                                                   UserUpdateDto userUpdateDto) {
        return ResponseEntity.ok(userService.updateUser(userUpdateDto));
    }

    @PostMapping("/{userId}/photo")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #userId)")
    public ResponseEntity<UserReadDto> uploadPhoto(@PathVariable Long userId,
                                                   @RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(profileImageService.replace(userId, file));
    }

    @DeleteMapping("/id/{id}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #id)")
    @Transactional
    public ResponseEntity<Boolean> toggleUser(@PathVariable Long id) {
        boolean toggledUser = userService.toggleUser(id);
        if (!toggledUser) {
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.ok().build();
        }
    }

    @DeleteMapping("/{banningId}/ban/{matchId}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #banningId)")
    @Transactional
    public ResponseEntity<Boolean> banUser (@PathVariable Long banningId,
                                            @PathVariable Long matchId){
        boolean result = userService.banUser(banningId, matchId);
        if (result) { return ResponseEntity.noContent().build(); }
        else return ResponseEntity.badRequest().build();
    }

    @GetMapping("/bannedlist/{userId}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #userId)")
    public ResponseEntity<List<UserReadDto>> readAllBannedByUserId(@PathVariable Long userId){
        List<UserReadDto> bannedList = userService.findAllBannedByUserId(userId);
        return ResponseEntity.ok(bannedList);
    }

    @PutMapping("/{banningId}/unban/{unbannedUserId}")
    @PreAuthorize("@ownershipSecurity.isUserOwner(authentication, #banningId)")
    @Transactional
    public ResponseEntity<Boolean> unbanUser (@PathVariable Long banningId,
                                              @PathVariable Long unbannedUserId) {
        boolean result = userService.unbanUser(banningId, unbannedUserId);
        if (result) { return ResponseEntity.ok().build(); }
        else return ResponseEntity.badRequest().build();
    }
}
