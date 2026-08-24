package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Domain.Entities.Artist;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.ArtistRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SpotifyAccountService {
    private final UserRepository userRepository;
    private final ArtistRepository artistRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User synchronize(Map<String, Object> profile, Map<String, Object> topArtists) {
        String spotifyId = requiredString(profile, "id");
        String email = requiredString(profile, "email");

        User user = userRepository.findBySpotifyId(spotifyId)
                .orElseGet(() -> userRepository.findByEmail(email).orElse(null));

        if (user == null) {
            user = User.builder()
                    .spotifyId(spotifyId)
                    .email(email)
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .active(true)
                    .build();
        }

        user.setSpotifyId(spotifyId);
        user.setEmail(email);
        user.setName(stringValue(profile.get("display_name")));
        user.setPhoto(firstImageUrl(profile.get("images")));

        User savedUser = userRepository.save(user);
        synchronizeArtists(savedUser, topArtists);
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
