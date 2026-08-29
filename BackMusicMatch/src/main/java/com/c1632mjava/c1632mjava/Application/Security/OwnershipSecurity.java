package com.c1632mjava.c1632mjava.Application.Security;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Match;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("ownershipSecurity")
@RequiredArgsConstructor
public class OwnershipSecurity {
    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;

    public boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    public boolean isRegularUser(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority()));
    }

    public boolean isUserOwner(Authentication authentication, Long userId) {
        if (authentication == null || userId == null) {
            return false;
        }
        return userRepository.findById(userId)
                .map(user -> authentication.getName().equals(user.getEmail()))
                .orElse(false);
    }

    public boolean hasLinkedSpotify(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(user -> user.isActive() && user.getSpotifyId() != null && !user.getSpotifyId().isBlank())
                .orElse(false);
    }

    public boolean isMatchParticipant(Authentication authentication, Long matchId) {
        if (authentication == null || matchId == null) {
            return false;
        }
        return matchRepository.findById(matchId)
                .map(match -> isParticipant(authentication, match.getUser1().getEmail(), match.getUser2().getEmail()))
                .orElse(false);
    }

    public boolean isChatParticipant(Authentication authentication, Long chatId) {
        if (authentication == null || chatId == null) {
            return false;
        }
        return chatRepository.findById(chatId)
                .map(chat -> isParticipant(authentication, chat.getSender().getEmail(), chat.getReceiver().getEmail()))
                .orElse(false);
    }

    private boolean isParticipant(Authentication authentication, String firstEmail, String secondEmail) {
        return authentication.getName().equals(firstEmail) || authentication.getName().equals(secondEmail);
    }
}
