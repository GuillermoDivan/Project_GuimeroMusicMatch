package com.guimero.musicmatch.application.helpers.spotify;

import com.guimero.musicmatch.infrastructure.events.SpotifyProfileSynchronizedEvent;
import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.Genre;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.GenreRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.SpotifyAuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SpotifyAccountService {
    private final UserRepository userRepository;
    private final ArtistRepository artistRepository;
    private final GenreRepository genreRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public User loginOrCreate(Map<String, Object> profile, Map<String, Object> topArtists) {
        String spotifyId = requiredString(profile, "id");
        String email = requiredString(profile, "email").trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findBySpotifyId(spotifyId).orElse(null);
        if (user == null && userRepository.existsByEmailIgnoreCase(email)) {
            throw new SpotifyAuthenticationException("spotify_link_required");
        }

        if (user == null) {
            user = User.builder()
                    .spotifyId(spotifyId)
                    .email(email)
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                     .active(true)
                     .build();
        } else if (!user.isActive()) {
            throw new SpotifyAuthenticationException("account_inactive");
        }

        if (user.getEmail() == null) {
            user.setEmail(email);
        }
        user.setName(stringValue(profile.get("display_name")));
        user.setPhoto(firstImageUrl(profile.get("images")));

        User savedUser = saveWithArtists(user, topArtists);
        eventPublisher.publishEvent(new SpotifyProfileSynchronizedEvent(savedUser.getUserId()));
        return savedUser;
    }

    @Transactional
    public User link(Long userId, Map<String, Object> profile, Map<String, Object> topArtists) {
        String spotifyId = requiredString(profile, "id");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new SpotifyAuthenticationException("local_account_not_found"));
        if (!user.isActive()) {
            throw new SpotifyAuthenticationException("account_inactive");
        }

        User spotifyOwner = userRepository.findBySpotifyId(spotifyId).orElse(null);
        if (spotifyOwner != null && !Objects.equals(spotifyOwner.getUserId(), userId)) {
            throw new SpotifyAuthenticationException("spotify_already_linked");
        }
        if (user.getSpotifyId() != null && !spotifyId.equals(user.getSpotifyId())) {
            throw new SpotifyAuthenticationException("local_account_already_linked");
        }

        user.setSpotifyId(spotifyId);
        String spotifyName = stringValue(profile.get("display_name"));
        String spotifyPhoto = firstImageUrl(profile.get("images"));
        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(spotifyName);
        }
        if (user.getPhoto() == null || user.getPhoto().isBlank()) {
            user.setPhoto(spotifyPhoto);
        }

        User savedUser = saveWithArtists(user, topArtists);
        eventPublisher.publishEvent(new SpotifyProfileSynchronizedEvent(savedUser.getUserId()));
        return savedUser;
    }

    private User saveWithArtists(User user, Map<String, Object> topArtists) {
        User savedUser = userRepository.save(user);
        synchronizeArtists(savedUser, topArtists);
        synchronizeGenres(savedUser, topArtists);
        return userRepository.save(savedUser);
    }

    private void synchronizeArtists(User user, Map<String, Object> topArtists) {
        Object rawItems = topArtists == null ? null : topArtists.get("items");
        if (!(rawItems instanceof List<?> items)) {
            return;
        }

        List<Artist> artists = user.getArtists() == null
                ? new ArrayList<>()
                : new ArrayList<>(user.getArtists());

        for (Object rawItem : items) {
            if (!(rawItem instanceof Map<?, ?> rawArtist)) {
                continue;
            }

            String artistId = stringValue(rawArtist.get("id"));
            String artistName = stringValue(rawArtist.get("name"));
            if (artistId == null || artistName == null || artists.stream()
                    .anyMatch(artist -> artistId.equals(artist.getArtistId()))) {
                continue;
            }

            Artist artist = artistRepository.findById(artistId).orElseGet(Artist::new);
            artist.setArtistId(artistId);
            artist.setArtistName(artistName);
            artists.add(artistRepository.save(artist));
        }

        user.setArtists(artists);
    }

    private void synchronizeGenres(User user, Map<String, Object> topArtists) {
        Object rawItems = topArtists == null ? null : topArtists.get("items");
        if (!(rawItems instanceof List<?> items)) {
            return;
        }

        Map<String, String> normalizedNames = new LinkedHashMap<>();
        for (Object rawItem : items) {
            if (!(rawItem instanceof Map<?, ?> rawArtist)
                    || !(rawArtist.get("genres") instanceof List<?> genres)) {
                continue;
            }
            for (Object rawGenre : genres) {
                String genreName = stringValue(rawGenre);
                if (genreName == null || genreName.isBlank()) {
                    continue;
                }
                String normalized = genreName.trim().toLowerCase(Locale.ROOT);
                normalizedNames.putIfAbsent(normalized, genreName.trim());
            }
        }

        List<Genre> genres = new ArrayList<>();
        for (String genreName : normalizedNames.values()) {
            Genre genre = genreRepository.findByGenreNameIgnoreCase(genreName).orElseGet(Genre::new);
            genre.setGenreName(genreName);
            genres.add(genreRepository.save(genre));
        }
        user.setGenres(genres);
    }

    private String requiredString(Map<String, Object> values, String key) {
        String value = stringValue(values.get(key));
        if (value == null) {
            throw new IllegalStateException("Spotify profile is missing " + key);
        }
        return value;
    }

    private String stringValue(Object value) {
        return value == null ? null : Objects.toString(value, null);
    }

    private String firstImageUrl(Object images) {
        if (!(images instanceof List<?> imageList) || imageList.isEmpty()) {
            return null;
        }
        Object first = imageList.get(0);
        if (!(first instanceof Map<?, ?> image)) {
            return null;
        }
        return stringValue(image.get("url"));
    }
}
