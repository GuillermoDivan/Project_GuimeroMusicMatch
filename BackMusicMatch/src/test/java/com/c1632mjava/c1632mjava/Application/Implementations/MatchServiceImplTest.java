package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Match.MatchCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Match.MatchReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.MatchMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.UserMapper;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Match;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.MatchRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Domain.Services.ChatService;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.MatchNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.MatchNotNullException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchServiceImplTest {
    @Mock ChatService chatService;
    @Mock MatchMapper matchMapper;
    @Mock MatchRepository matchRepository;
    @Mock UserService userService;
    @Mock UserMapper userMapper;
    @Mock UserRepository userRepository;
    @InjectMocks MatchServiceImpl service;

    @Test
    void findMatchReturnsOnlyActiveMatches() {
        Match match = match(8L, true);
        MatchReadDto expected = new MatchReadDto(8L, 80F, null, null, null, null);
        when(matchRepository.findById(8L)).thenReturn(Optional.of(match));
        when(matchMapper.convertMatchToRead(match)).thenReturn(expected);

        assertEquals(expected, service.findMatchById(8L));

        Match inactive = match(9L, false);
        when(matchRepository.findById(9L)).thenReturn(Optional.of(inactive));
        assertThrows(MatchNotFoundException.class, () -> service.findMatchById(9L));
        assertThrows(MatchNotFoundException.class, () -> service.findMatchById(10L));
        assertThrows(RuntimeException.class, () -> service.findMatchById(0L));
    }

    @Test
    void createBuildsChatAndRejectsExistingMatch() {
        User first = user(1L);
        User second = user(2L);
        Match mapped = new Match();
        Chat chat = new Chat();
        when(matchMapper.convertCreateToMatch(any())).thenReturn(mapped);
        when(userRepository.findById(1L)).thenReturn(Optional.of(first));
        when(userRepository.findById(2L)).thenReturn(Optional.of(second));
        when(matchRepository.findBetweenUsers(first, second)).thenReturn(Optional.empty());
        when(chatService.create(any())).thenReturn(chat);
        when(matchRepository.save(mapped)).thenReturn(mapped);
        when(matchMapper.convertMatchToRead(mapped)).thenReturn(null);

        assertEquals(null, service.createMatch(new MatchCreateDto(80F, 1L, 2L)));

        assertEquals(first, mapped.getUser1());
        assertEquals(second, mapped.getUser2());
        assertEquals(chat, mapped.getChat());
        assertEquals(mapped, chat.getMatch());
        assertEquals(true, mapped.getActive());
        assertNotNull(mapped.getDateOfMatch());

        when(matchRepository.findBetweenUsers(first, second)).thenReturn(Optional.of(mapped));
        assertThrows(MatchNotNullException.class,
                () -> service.createMatch(new MatchCreateDto(80F, 1L, 2L)));
        verify(chatService).create(any());
    }

    @Test
    void createRejectsNullOrMissingUsers() {
        assertThrows(MatchNotNullException.class, () -> service.createMatch(null));
        when(matchMapper.convertCreateToMatch(any())).thenReturn(new Match());
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> service.createMatch(new MatchCreateDto(80F, 1L, 2L)));
        verify(chatService, never()).create(any());
    }

    @Test
    void deleteDeactivatesMatchAndChat() {
        Match match = match(8L, true);
        Chat chat = new Chat();
        chat.setActive(true);
        match.setChat(chat);
        when(matchRepository.findById(8L)).thenReturn(Optional.of(match));

        service.deleteMatch(8L);

        assertEquals(false, match.getActive());
        assertEquals(false, match.getActiveBeforeUserDeactivation());
        assertEquals(false, chat.getActive());
        verify(matchRepository).save(match);
        assertThrows(MatchNotFoundException.class, () -> service.deleteMatch(8L));
    }

    @Test
    void existsBetweenRequiresBothUsersAndFindsEitherDirection() {
        User first = user(1L);
        User second = user(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(first));
        when(userRepository.findById(2L)).thenReturn(Optional.of(second));
        when(matchRepository.findBetweenUsers(first, second)).thenReturn(Optional.of(match(8L, true)));

        assertEquals(true, service.existsBetween(1L, 2L));
        when(userRepository.findById(3L)).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> service.existsBetween(1L, 3L));
    }

    @Test
    void findAllMatchesLoadsUserAndMapsPage() {
        User user = user(1L);
        Match match = match(8L, true);
        MatchReadDto expected = new MatchReadDto(8L, 80F, null, null, null, null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findAllByUser1AndActiveIsTrueOrUser2AndActiveIsTrue(
                user, user, PageRequest.of(0, 10))).thenReturn(new PageImpl<>(List.of(match)));
        when(matchMapper.convertMatchToRead(match)).thenReturn(expected);

        assertEquals(List.of(expected), service.findAllMatchesByUserId(1L, PageRequest.of(0, 10)).getContent());
        assertThrows(UserNotFoundException.class,
                () -> service.findAllMatchesByUserId(2L, PageRequest.of(0, 10)));
    }

    private Match match(Long id, boolean active) {
        Match match = new Match();
        match.setMatchId(id);
        match.setActive(active);
        return match;
    }

    private User user(Long id) {
        return User.builder().userId(id).email(id + "@example.com").build();
    }
}
