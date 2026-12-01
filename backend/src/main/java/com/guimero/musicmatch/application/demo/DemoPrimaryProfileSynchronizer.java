package com.guimero.musicmatch.application.demo;

import com.guimero.musicmatch.infrastructure.events.SpotifyProfileSynchronizedEvent;
import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoPrimaryProfileSynchronizer {
    private static final String DEMO_MATCH_EMAIL = "nico.demo@musicmatch.local";

    private final UserRepository userRepository;
    private final ArtistRepository artistRepository;

    @Value("${app.demo.primary-email:}")
    private String primaryEmail;

    @Transactional
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void synchronize(SpotifyProfileSynchronizedEvent event) {
        if (primaryEmail == null || primaryEmail.isBlank()) {
            return;
        }

        User primary = userRepository.findById(event.userId()).orElse(null);
        if (primary == null || !primaryEmail.equalsIgnoreCase(primary.getEmail())
                || primary.getArtists() == null || primary.getArtists().isEmpty()) {
            return;
        }

        User demoMatch = userRepository.findByEmailIgnoreCase(DEMO_MATCH_EMAIL).orElse(null);
        if (demoMatch == null) {
            return;
        }

        List<Artist> artists = new ArrayList<>(primary.getArtists());
        addArtist(artists, "tame-impala", "Tame Impala");
        addArtist(artists, "air", "Air");
        demoMatch.setArtists(artists);
        userRepository.save(demoMatch);
    }

    private void addArtist(List<Artist> artists, String artistId, String artistName) {
        if (artists.stream().anyMatch(artist -> artistId.equals(artist.getArtistId()))) {
            return;
        }
        Artist artist = artistRepository.findById(artistId).orElseGet(Artist::new);
        artist.setArtistId(artistId);
        artist.setArtistName(artistName);
        artists.add(artistRepository.save(artist));
    }
}
