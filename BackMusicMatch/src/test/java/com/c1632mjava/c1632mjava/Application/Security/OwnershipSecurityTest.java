package com.c1632mjava.c1632mjava.Application.Security;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Match;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.UserRole;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnershipSecurityTest {
    @Mock UserRepository userRepository;
    @Mock MatchRepository matchRepository;
    @Mock ChatRepository chatRepository;
    @InjectMocks OwnershipSecurity security;

    @Test
    void onlyAdminAuthorityPassesAdminCheck() {
        assertTrue(security.isAdmin(authentication("admin@example.com", "ROLE_ADMIN")));
        assertFalse(security.isAdmin(authentication("user@example.com", "ROLE_USER")));
        assertFalse(security.isAdmin(null));
    }

    @Test
    void regularUserAuthorityIsSeparateFromAdminAuthority() {
        assertTrue(security.isRegularUser(authentication("user@example.com", "ROLE_USER")));
        assertFalse(security.isRegularUser(authentication("admin@example.com", "ROLE_ADMIN")));
    }

    @Test
    void userOwnershipRequiresMatchingEmail() {
        User user = User.builder().userId(3L).email("owner@example.com").build();
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));

        assertTrue(security.isUserOwner(authentication("owner@example.com", "ROLE_USER"), 3L));
        assertFalse(security.isUserOwner(authentication("other@example.com", "ROLE_USER"), 3L));
        assertFalse(security.isUserOwner(null, 3L));
    }

    @Test
    void chatParticipationRequiresOneOfTheChatUsers() {
        User sender = User.builder().userId(1L).email("sender@example.com").build();
        User receiver = User.builder().userId(2L).email("receiver@example.com").build();
        Chat chat = new Chat();
        chat.setChatId(9L);
        chat.setSender(sender);
        chat.setReceiver(receiver);
        when(chatRepository.findById(9L)).thenReturn(Optional.of(chat));

        assertTrue(security.isChatParticipant(authentication("sender@example.com", "ROLE_USER"), 9L));
        assertTrue(security.isChatParticipant(authentication("receiver@example.com", "ROLE_USER"), 9L));
        assertFalse(security.isChatParticipant(authentication("outsider@example.com", "ROLE_USER"), 9L));
        assertFalse(security.isChatParticipant(null, 9L));
    }

    @Test
    void linkedSpotifyRequiresActiveUserWithSpotifyId() {
        User linked = User.builder().email("linked@example.com").spotifyId("spotify-1").active(true).build();
        User inactive = User.builder().email("inactive@example.com").spotifyId("spotify-2").active(false).build();
        when(userRepository.findByEmailIgnoreCase("linked@example.com")).thenReturn(Optional.of(linked));
        when(userRepository.findByEmailIgnoreCase("inactive@example.com")).thenReturn(Optional.of(inactive));

        assertTrue(security.hasLinkedSpotify(authentication("linked@example.com", "ROLE_USER")));
        assertFalse(security.hasLinkedSpotify(authentication("inactive@example.com", "ROLE_USER")));
        assertFalse(security.hasLinkedSpotify(authentication("missing@example.com", "ROLE_USER")));
        assertFalse(security.hasLinkedSpotify(null));
    }

    @Test
    void matchParticipationRequiresEitherMatchUser() {
        User first = User.builder().email("first@example.com").build();
        User second = User.builder().email("second@example.com").build();
        Match match = new Match();
        match.setUser1(first);
        match.setUser2(second);
        when(matchRepository.findById(7L)).thenReturn(Optional.of(match));

        assertTrue(security.isMatchParticipant(authentication("first@example.com", "ROLE_USER"), 7L));
        assertTrue(security.isMatchParticipant(authentication("second@example.com", "ROLE_USER"), 7L));
        assertFalse(security.isMatchParticipant(authentication("other@example.com", "ROLE_USER"), 7L));
        assertFalse(security.isMatchParticipant(null, 7L));
        assertFalse(security.isMatchParticipant(authentication("first@example.com", "ROLE_USER"), null));
    }

    private UsernamePasswordAuthenticationToken authentication(String email, String role) {
        return new UsernamePasswordAuthenticationToken(email, null, List.of(new SimpleGrantedAuthority(role)));
    }
}
