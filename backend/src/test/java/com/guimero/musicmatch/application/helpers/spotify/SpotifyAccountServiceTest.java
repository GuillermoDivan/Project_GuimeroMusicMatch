package com.guimero.musicmatch.application.helpers.spotify;

import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.Genre;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.GenreRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.SpotifyAuthenticationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.ApplicationEventPublisher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpotifyAccountServiceTest {
    @Mock UserRepository userRepository;
    @Mock ArtistRepository artistRepository;
    @Mock GenreRepository genreRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks SpotifyAccountService service;

    @Test
    void loginOrCreateNormalizesProfileAndSynchronizesDistinctArtistsAndGenres() {
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase("person@example.com")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("generated-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(artistRepository.findById("artist-1")).thenReturn(Optional.empty());
        when(artistRepository.save(any(Artist.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(genreRepository.findByGenreNameIgnoreCase(any())).thenReturn(Optional.empty());
        when(genreRepository.save(any(Genre.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.loginOrCreate(profile(), topArtists(
                item("artist-1", "Artist One", List.of("Rock", " rock ", "")),
                item(null, "Ignored", List.of("pop")),
                "not-an-artist"));

        assertEquals("person@example.com", result.getEmail());
        assertEquals("Person", result.getName());
        assertEquals("https://image.example/photo.jpg", result.getPhoto());
        assertEquals("spotify-1", result.getSpotifyId());
        assertEquals("generated-password", result.getPassword());
        assertEquals(1, result.getArtists().size());
        assertEquals("artist-1", result.getArtists().get(0).getArtistId());
        assertEquals(2, result.getGenres().size());
        assertEquals("Rock", result.getGenres().get(0).getGenreName());
        assertEquals("pop", result.getGenres().get(1).getGenreName());
    }

    @Test
    void loginOrCreateRejectsEmailCollisionAndInactiveSpotifyAccount() {
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase("person@example.com")).thenReturn(true);
        SpotifyAuthenticationException emailError = assertThrows(SpotifyAuthenticationException.class,
                () -> service.loginOrCreate(profile(), null));
        assertEquals("spotify_link_required", emailError.getErrorCode());

        User inactive = user(7L, "person@example.com", false);
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.of(inactive));
        SpotifyAuthenticationException inactiveError = assertThrows(SpotifyAuthenticationException.class,
                () -> service.loginOrCreate(profile(), null));
        assertEquals("account_inactive", inactiveError.getErrorCode());
    }

    @Test
    void linkRejectsInvalidOwnershipStates() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());
        assertEquals("local_account_not_found", assertThrows(SpotifyAuthenticationException.class,
                () -> service.link(7L, Map.of("id", "spotify-1"), null)).getErrorCode());

        User inactive = user(7L, "person@example.com", false);
        when(userRepository.findById(7L)).thenReturn(Optional.of(inactive));
        assertEquals("account_inactive", assertThrows(SpotifyAuthenticationException.class,
                () -> service.link(7L, Map.of("id", "spotify-1"), null)).getErrorCode());

        User active = user(7L, "person@example.com", true);
        User otherOwner = user(8L, "other@example.com", true);
        when(userRepository.findById(7L)).thenReturn(Optional.of(active));
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.of(otherOwner));
        assertEquals("spotify_already_linked", assertThrows(SpotifyAuthenticationException.class,
                () -> service.link(7L, Map.of("id", "spotify-1"), null)).getErrorCode());

        active.setSpotifyId("different-spotify");
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.empty());
        assertEquals("local_account_already_linked", assertThrows(SpotifyAuthenticationException.class,
                () -> service.link(7L, Map.of("id", "spotify-1"), null)).getErrorCode());
    }

    @Test
    void linkPreservesExistingProfileFieldsAndAddsSpotifyData() {
        User user = user(7L, "person@example.com", true);
        user.setName("Local Name");
        user.setPhoto("local-photo");
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.link(7L, profile(), null);

        assertEquals("spotify-1", result.getSpotifyId());
        assertEquals("Local Name", result.getName());
        assertEquals("local-photo", result.getPhoto());
        assertNull(result.getArtists());
        verify(artistRepository, never()).save(any());
        verify(genreRepository, never()).save(any());
    }

    @Test
    void existingAccountFillsMissingEmailAndHandlesExistingArtistAndMissingImages() {
        User user = user(7L, null, true);
        Artist existingArtist = new Artist();
        existingArtist.setArtistId("artist-1");
        user.setArtists(new ArrayList<>(List.of(existingArtist)));
        Map<String, Object> profile = new HashMap<>();
        profile.put("id", "spotify-1");
        profile.put("email", " PERSON@Example.COM ");
        profile.put("display_name", "Person");
        Map<String, Object> newArtist = item("artist-2", "Artist Two", List.of());
        Map<String, Object> duplicateArtist = item("artist-1", "Artist One", List.of());
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(artistRepository.findById("artist-2")).thenReturn(Optional.empty());
        when(artistRepository.save(any(Artist.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.loginOrCreate(profile, topArtists(duplicateArtist, newArtist));

        assertEquals("person@example.com", result.getEmail());
        assertEquals("Person", result.getName());
        assertNull(result.getPhoto());
        assertEquals(2, result.getArtists().size());
        verify(artistRepository, never()).findById("artist-1");
    }

    @Test
    void linkFillsBlankLocalFieldsAndAllowsSameSpotifyOwner() {
        User user = user(7L, "person@example.com", true);
        user.setName(" ");
        user.setPhoto(" ");
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.findBySpotifyId("spotify-1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Map<String, Object> profile = new HashMap<>();
        profile.put("id", "spotify-1");
        profile.put("display_name", "Spotify Name");
        profile.put("images", List.of("not-an-image"));

        User result = service.link(7L, profile, null);

        assertEquals("Spotify Name", result.getName());
        assertNull(result.getPhoto());
    }

    @Test
    void rejectsProfileMissingRequiredValues() {
        assertThrows(IllegalStateException.class,
                () -> service.loginOrCreate(Map.of("email", "person@example.com"), null));
        assertThrows(IllegalStateException.class,
                () -> service.loginOrCreate(Map.of("id", "spotify-1"), null));
    }

    private Map<String, Object> profile() {
        Map<String, Object> profile = new HashMap<>();
        profile.put("id", "spotify-1");
        profile.put("email", " PERSON@Example.COM ");
        profile.put("display_name", "Person");
        profile.put("images", List.of(Map.of("url", "https://image.example/photo.jpg")));
        return profile;
    }

    private Map<String, Object> topArtists(Object... items) {
        return Map.of("items", Arrays.asList(items));
    }

    private Map<String, Object> item(String id, String name, List<String> genres) {
        Map<String, Object> item = new HashMap<>();
        if (id != null) item.put("id", id);
        item.put("name", name);
        item.put("genres", genres);
        return item;
    }

    private User user(Long id, String email, boolean active) {
        return User.builder().userId(id).email(email).active(active).build();
    }
}
