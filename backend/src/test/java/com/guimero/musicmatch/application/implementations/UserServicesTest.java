package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.application.helpers.location.LocationService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.dtos.mappers.ArtistMapper;
import com.guimero.musicmatch.domain.dtos.mappers.GenreMapper;
import com.guimero.musicmatch.domain.dtos.mappers.UserMapper;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserUpdateDto;
import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Genre;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.Gender;
import com.guimero.musicmatch.domain.entities.enums.SocialBattery;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.GenreRepository;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.MatchNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServicesTest {
    @Mock UserRepository userRepository;
    @Mock UserMapper userMapper;
    @Mock ArtistRepository artistRepository;
    @Mock ArtistMapper artistMapper;
    @Mock GenreRepository genreRepository;
    @Mock GenreMapper genreMapper;
    @Mock MatchRepository matchRepository;
    @Mock ChatRepository chatRepository;
    @Mock MatchPreferencesRepository matchPreferencesRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock LocationService locations;
    @Mock EntityManager entityManager;
    @InjectMocks UserProfileServiceImpl profileService;
    @InjectMocks UserAccountServiceImpl accountService;
    @InjectMocks UserRelationshipServiceImpl relationshipService;

    @BeforeEach void accountLockFixture() {
        Mockito.lenient().when(userRepository.lockById(ArgumentMatchers.anyLong()))
            .thenAnswer(invocation -> userRepository.findById(invocation.getArgument(0)));
    }

    @Test
    void updateActiveUserChangesProvidedProfileFieldsAndEncodesPassword() {
        User user = user(1L, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-password")).thenReturn("encoded");
        when(userMapper.convertUserToRead(user)).thenReturn(read(1L, null));

        profileService.updateUser(new UserUpdateDto(1L, "New Name", "new-password", LocalDate.of(1991, 2, 3),
                "https://photo.example/avatar.jpg", Gender.OTRX, "they/them", "Description",
                SocialBattery.AVAILABLE, "Song"));

        assertEquals("New Name", user.getName());
        assertEquals("encoded", user.getPassword());
        assertEquals(LocalDate.of(1991, 2, 3), user.getBirthdate());
        assertEquals("https://photo.example/avatar.jpg", user.getPhoto());
        assertEquals(Gender.OTRX, user.getGender());
        assertEquals(SocialBattery.AVAILABLE, user.getSocialBattery());
        assertEquals("Song", user.getCurrentSong());
        verify(userRepository).save(user);
    }

    @Test
    void updateRejectsInvalidPhotoAndDoesNotSaveInactiveUser() {
        User user = user(1L, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class, () -> profileService.updateUser(
                new UserUpdateDto(1L, null, null, null, "javascript:bad", null, null, null, null, null)));
        verify(userRepository, never()).save(any());

        User inactive = user(2L, false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(inactive));
        when(userMapper.convertUserToRead(inactive)).thenReturn(read(2L, null));
        profileService.updateUser(new UserUpdateDto(2L, "ignored", "password", null, null, null, null, null, null, null));
        assertEquals(null, inactive.getName());
        verify(userRepository, never()).save(inactive);
    }

    @Test
    void updateSkipsNullAndBlankOptionalFieldsAndAcceptsLocalPhotoReferences() {
        User user = user(1L, true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userMapper.convertUserToRead(user)).thenReturn(read(1L, null));

        profileService.updateUser(new UserUpdateDto(1L, null, "   ", null,
                "/default-avatar.svg", null, null, null, null, null));
        profileService.updateUser(new UserUpdateDto(1L, null, null, null,
                "/media/profile-images/123e4567-e89b-12d3-a456-426614174000.png",
                null, null, null, null, null));

        assertEquals("/media/profile-images/123e4567-e89b-12d3-a456-426614174000.png", user.getPhoto());
    }

    @Test
    void toggleDeactivationDisablesAndLaterRestoresRelatedMatchesAndChat() {
        User user = user(1L, true);
        User other = user(2L, true);
        Chat chat = new Chat();
        chat.setActive(true);
        Match match = new Match();
        match.setActive(true);
        match.setUser1(user);
        match.setUser2(other);
        match.setChat(chat);
        MatchPreferences preferences = new MatchPreferences();
        preferences.setActive(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchPreferencesRepository.findByUserId(1L)).thenReturn(Optional.of(preferences));
        when(matchRepository.findAllByUser1OrUser2(user, user)).thenReturn(List.of(match));

        assertEquals(false, accountService.toggleUser(1L));
        assertEquals(false, match.getActive());
        assertEquals(true, match.getActiveBeforeUserDeactivation());
        assertEquals(false, chat.getActive());
        assertEquals(false, preferences.isActive());

        assertEquals(true, accountService.toggleUser(1L));
        assertEquals(true, match.getActive());
        assertEquals(false, match.getActiveBeforeUserDeactivation());
        assertEquals(true, chat.getActive());
        assertEquals(true, preferences.isActive());
        verify(chatRepository, Mockito.times(2)).save(chat);
    }

    @Test
    void toggleDoesNotRestoreMatchWhenOtherUserIsInactive() {
        User user = user(1L, false);
        User other = user(2L, false);
        Match match = new Match();
        match.setActive(false);
        match.setActiveBeforeUserDeactivation(true);
        match.setUser1(user);
        match.setUser2(other);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findAllByUser1OrUser2(user, user)).thenReturn(List.of(match));

        accountService.toggleUser(1L);

        assertEquals(true, user.isActive());
        assertEquals(false, match.getActive());
        verify(matchRepository).save(match);
    }

    @Test
    void toggleHandlesInactiveMatchesAndMatchesWithoutChats() {
        User user = user(1L, true);
        User other = user(2L, true);
        Match inactiveMatch = new Match();
        inactiveMatch.setActive(false);
        inactiveMatch.setUser1(user);
        inactiveMatch.setUser2(other);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findAllByUser1OrUser2(user, user)).thenReturn(List.of(inactiveMatch));
        when(matchPreferencesRepository.findByUserId(1L)).thenReturn(Optional.empty());

        accountService.toggleUser(1L);
        assertEquals(false, inactiveMatch.getActive());

        Match restorableWithoutChat = new Match();
        restorableWithoutChat.setActive(false);
        restorableWithoutChat.setActiveBeforeUserDeactivation(true);
        restorableWithoutChat.setUser1(user);
        restorableWithoutChat.setUser2(other);
        when(matchRepository.findAllByUser1OrUser2(user, user)).thenReturn(List.of(restorableWithoutChat));
        accountService.toggleUser(1L);
        assertEquals(true, restorableWithoutChat.getActive());
    }

    @Test
    void likedArtistsAndGenresReplaceUserCollectionsAndSaveNewValues() {
        User user = user(1L, true);
        Artist artist = new Artist();
        artist.setArtistId("artist-1");
        Genre genre = new Genre();
        genre.setGenreId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(artistMapper.convertDtoToArtist(new ArtistDto("artist-1", "Artist"))).thenReturn(artist);
        when(artistRepository.existsById("artist-1")).thenReturn(false);
        when(artistRepository.save(artist)).thenReturn(artist);
        when(genreMapper.convertDtoToGenre(new GenreDto(1L, "Rock"))).thenReturn(genre);
        when(genreRepository.existsById(1L)).thenReturn(false);
        when(genreRepository.save(genre)).thenReturn(genre);
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.convertUserToRead(user)).thenReturn(read(1L, null));

        profileService.addLikedArtistToUser(List.of(new ArtistDto("artist-1", "Artist")), 1L);
        profileService.addLikedGenreToUser(List.of(new GenreDto(1L, "Rock")), 1L);

        assertEquals(List.of(artist), user.getArtists());
        assertEquals(List.of(genre), user.getGenres());
        verify(artistRepository).save(artist);
        verify(genreRepository).save(genre);
    }

    @Test
    void banAndUnbanUpdateMatchChatAndBannedUsers() {
        User user = user(1L, true);
        User other = user(2L, true);
        Match match = new Match();
        match.setActive(true);
        match.setUser1(user);
        match.setUser2(other);
        Chat chat = new Chat();
        chat.setActive(true);
        match.setChat(chat);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findById(4L)).thenReturn(Optional.of(match));

        assertEquals(true, relationshipService.banUser(1L, 4L));
        assertEquals(List.of(2L), user.getBannedUsers());
        assertEquals(false, match.getActive());
        assertEquals(false, chat.getActive());

        match.setActive(true);
        assertEquals(true, relationshipService.banUser(1L, 4L));
        verify(matchRepository, Mockito.times(1)).save(match);

        when(userRepository.existsById(2L)).thenReturn(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(other));
        when(matchRepository.findBetweenUsers(user, other)).thenReturn(Optional.of(match));
        relationshipService.unbanUser(1L, 2L);
        assertEquals(List.of(), user.getBannedUsers());
        assertEquals(true, match.getActive());
        assertEquals(true, chat.getActive());
    }

    @Test
    void secondMatchParticipantCanBanWithoutAChatAndUnbanWithoutExistingMatch() {
        User user = user(1L, true);
        User other = user(2L, true);
        Match match = new Match();
        match.setActive(true);
        match.setUser1(user);
        match.setUser2(other);
        when(userRepository.findById(2L)).thenReturn(Optional.of(other));
        when(matchRepository.findById(4L)).thenReturn(Optional.of(match));

        relationshipService.banUser(2L, 4L);
        assertEquals(List.of(1L), other.getBannedUsers());
        verify(chatRepository, never()).save(any());

        when(userRepository.existsById(1L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findBetweenUsers(other, user)).thenReturn(Optional.empty());
        relationshipService.unbanUser(2L, 1L);
        assertEquals(List.of(), other.getBannedUsers());
    }

    @Test
    void invalidBanAndUnbanOperationsAreRejected() {
        User user = user(1L, true);
        User other = user(2L, true);
        Match match = new Match();
        match.setActive(false);
        match.setUser1(user);
        match.setUser2(other);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(matchRepository.findById(4L)).thenReturn(Optional.of(match));
        assertThrows(MatchNotFoundException.class, () -> relationshipService.banUser(1L, 4L));

        user.setBannedUsers(new ArrayList<>());
        when(userRepository.existsById(2L)).thenReturn(false);
        assertThrows(UserNotFoundException.class, () -> relationshipService.unbanUser(1L, 2L));
    }

    @Test
    void findUserAndBannedUsersMapResultsAndValidateMissingUsers() {
        User user = user(1L, true);
        User banned = user(2L, true);
        user.setBannedUsers(List.of(2L));
        UserReadDto userDto = read(1L, List.of(2L));
        UserReadDto bannedDto = read(2L, null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.findById(2L)).thenReturn(Optional.of(banned));
        when(userMapper.convertUserToRead(user)).thenReturn(userDto);
        when(userMapper.convertUserToRead(banned)).thenReturn(bannedDto);

        assertEquals(userDto, profileService.findUserById(1L));
        assertEquals(List.of(bannedDto), relationshipService.findAllBannedByUserId(1L));
        assertThrows(UserNotFoundException.class, () -> profileService.findUserById(3L));
    }

    @Test
    void findByEmailAndEmptyBannedListAreSupported() {
        User user = user(1L, true);
        UserReadDto dto = read(1L, null);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userMapper.convertUserToRead(user)).thenReturn(dto);
        assertEquals(dto, profileService.findUserByEmail("user@example.com"));
        assertEquals(List.of(), relationshipService.findAllBannedByUserId(1L));
    }

    @Test
    void findAllUsersDelegatesPagingAndMapsUsers() {
        User user = user(1L, true);
        UserReadDto dto = read(1L, null);
        when(userRepository.findAllByActive(true, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(user)));
        when(userMapper.convertUserToRead(user)).thenReturn(dto);

        assertEquals(List.of(dto), profileService.findAllUsers(true, PageRequest.of(0, 10)).getContent());
    }

    private User user(Long id, boolean active) {
        return User.builder().userId(id).email(id + "@example.com").active(active).build();
    }

    private UserReadDto read(Long id, List<Long> banned) {
        return new UserReadDto(id, null, null, null, null, null, null, null, null,
                false, null, null, banned);
    }
}
