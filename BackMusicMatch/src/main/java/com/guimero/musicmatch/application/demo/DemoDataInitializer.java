package com.guimero.musicmatch.application.demo;

import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Genre;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.CompatibilityPercentage;
import com.guimero.musicmatch.domain.entities.enums.Distance;
import com.guimero.musicmatch.domain.entities.enums.Gender;
import com.guimero.musicmatch.domain.entities.enums.SocialBattery;
import com.guimero.musicmatch.domain.entities.enums.UserRole;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.GenreRepository;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.MessageRepository;
import com.guimero.musicmatch.domain.repositories.ReportedMessageRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {
    private static final String SOFIA_EMAIL = "sofia.demo@musicmatch.local";
    private static final String NICO_EMAIL = "nico.demo@musicmatch.local";
    private static final String ADMIN_EMAIL = "moderadora.demo@musicmatch.local";
    private static final Map<String, String> ARTIST_NAMES = Map.of(
            "radiohead", "Radiohead",
            "bjork", "Björk",
            "daft-punk", "Daft Punk",
            "massive-attack", "Massive Attack",
            "air", "Air",
            "tame-impala", "Tame Impala"
    );

    private final UserRepository userRepository;
    private final ArtistRepository artistRepository;
    private final GenreRepository genreRepository;
    private final MatchPreferencesRepository preferencesRepository;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;
    private final ReportedMessageRepository reportedMessageRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.password:MusicMatchDemo123!}")
    private String demoPassword;

    @Value("${app.demo.reset-on-startup:true}")
    private boolean resetOnStartup;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User sofia = userRepository.findByEmailIgnoreCase(SOFIA_EMAIL).orElse(null);
        User nico = userRepository.findByEmailIgnoreCase(NICO_EMAIL).orElse(null);
        if (resetOnStartup) {
            resetRelationships(sofia, nico);
        }

        sofia = saveUser(sofia, new DemoUser(
                SOFIA_EMAIL,
                "Sofía Lumen",
                "demo:sofia-lumen",
                Gender.FEMENINO,
                LocalDate.of(1997, 4, 16),
                "Una playlist para cada estado de ánimo.",
                "Midnight City",
                SocialBattery.AVAILABLE,
                List.of("radiohead", "bjork", "daft-punk", "massive-attack", "air"),
                List.of("indie pop", "electrónica", "alternativo")));
        nico = saveUser(nico, new DemoUser(
                NICO_EMAIL,
                "Nico Beat",
                "demo:nico-beat",
                Gender.MASCULINO,
                LocalDate.of(1995, 9, 2),
                "Colecciono canciones para caminar de noche.",
                "Teardrop",
                SocialBattery.AWAY,
                List.of("radiohead", "bjork", "daft-punk", "massive-attack", "tame-impala"),
                List.of("indie pop", "electrónica", "psicodélico")));

        savePreferences(sofia);
        savePreferences(nico);
        saveAdmin();
    }

    private User saveUser(User existing, DemoUser data) {
        User user = existing == null ? new User() : existing;
        user.setEmail(data.email());
        user.setPassword(passwordEncoder.encode(demoPassword));
        user.setName(data.name());
        user.setSpotifyId(data.spotifyId());
        user.setBirthdate(data.birthdate());
        user.setPhoto("/default-avatar.svg");
        user.setGender(data.gender());
        user.setPronouns(data.gender() == Gender.FEMENINO ? "ella" : "él");
        user.setDescription(data.description());
        user.setSocialBattery(data.socialBattery());
        user.setCurrentSong(data.currentSong());
        user.setActive(true);
        user.setRole(UserRole.USER);
        user.setBannedUsers(new ArrayList<>());
        user.setArtists(resolveArtists(data.artists()));
        user.setGenres(resolveGenres(data.genres()));
        return userRepository.saveAndFlush(user);
    }

    private void savePreferences(User user) {
        MatchPreferences preferences = preferencesRepository.findByUserId(user.getUserId())
                .orElseGet(MatchPreferences::new);
        preferences.setUserId(user.getUserId());
        preferences.setFemale(true);
        preferences.setMale(true);
        preferences.setOther(true);
        preferences.setMinAge(18);
        preferences.setMaxAge(100);
        preferences.setDistance(Distance.CERCA);
        preferences.setCompatibilityPercentage(CompatibilityPercentage.NO_DESAFINAN);
        preferences.setLongTermRelationship(true);
        preferences.setJustFriends(true);
        preferences.setRightNow(true);
        preferences.setActive(true);
        preferencesRepository.save(preferences);
    }

    private void saveAdmin() {
        User admin = userRepository.findByEmailIgnoreCase(ADMIN_EMAIL).orElseGet(User::new);
        admin.setEmail(ADMIN_EMAIL);
        admin.setPassword(passwordEncoder.encode(demoPassword));
        admin.setName("Moderadora MusicMatch");
        admin.setActive(true);
        admin.setRole(UserRole.ADMIN);
        admin.setSpotifyId(null);
        userRepository.save(admin);
    }

    private List<Artist> resolveArtists(List<String> artistIds) {
        List<Artist> artists = new ArrayList<>();
        for (String artistId : artistIds) {
            Artist artist = artistRepository.findById(artistId).orElseGet(Artist::new);
            artist.setArtistId(artistId);
            artist.setArtistName(ARTIST_NAMES.getOrDefault(artistId, artistId));
            artists.add(artistRepository.save(artist));
        }
        return artists;
    }

    private List<Genre> resolveGenres(List<String> genreNames) {
        List<Genre> genres = new ArrayList<>();
        for (String genreName : genreNames) {
            Genre genre = genreRepository.findByGenreNameIgnoreCase(genreName).orElseGet(Genre::new);
            genre.setGenreName(genreName);
            genres.add(genreRepository.save(genre));
        }
        return genres;
    }

    private void resetRelationships(User... users) {
        Set<Match> matches = new HashSet<>();
        for (User user : users) {
            if (user == null) {
                continue;
            }
            matches.addAll(matchRepository.findAllByUser1OrUser2(user, user));
        }
        for (Match match : matches) {
            Chat chat = match.getChat();
            if (chat != null) {
                reportedMessageRepository.deleteAllByChat(chat);
                messageRepository.deleteAllByChat(chat);
            }
            matchRepository.delete(match);
            if (chat != null) {
                chatRepository.delete(chat);
            }
        }
    }

    private record DemoUser(
            String email,
            String name,
            String spotifyId,
            Gender gender,
            LocalDate birthdate,
            String description,
            String currentSong,
            SocialBattery socialBattery,
            List<String> artists,
            List<String> genres
    ) {
    }
}
