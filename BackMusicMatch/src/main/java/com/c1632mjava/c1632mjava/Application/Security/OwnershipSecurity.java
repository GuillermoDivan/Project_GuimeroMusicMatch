package com.c1632mjava.c1632mjava.Application.Security;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Match;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import java.util.Arrays;

@Component("ownershipSecurity")
@RequiredArgsConstructor
public class OwnershipSecurity {
    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;

    @Value("${app.admin.emails:}")
    private String adminEmails;

    public boolean isAdmin(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return false;
        }
        return Arrays.stream(adminEmails.split(","))
                .map(String::trim)
                .map(String::toLowerCase)
                .anyMatch(authentication.getName()::equalsIgnoreCase);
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
