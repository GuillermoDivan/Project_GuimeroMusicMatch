package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.application.helpers.location.LocationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.UserAccountService;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserAccountServiceImpl implements UserAccountService {
    private final UserRepository userRepository;
    private final MatchPreferencesRepository matchPreferencesRepository;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;
    private final LocationService locations;
    private final EntityManager entityManager;

    @Override
    @Transactional
    public boolean toggleUser(Long id) {
        User user = userRepository.lockById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        entityManager.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        boolean activating = !user.isActive();
        if (!activating) locations.invalidateLocked(id);
        user.setActive(activating);
        userRepository.save(user);

        matchPreferencesRepository.findByUserId(id).ifPresent(preferences -> {
            preferences.setActive(activating);
            matchPreferencesRepository.save(preferences);
        });

        List<Match> matches = matchRepository.findAllByUser1OrUser2(user, user);
        for (Match match : matches) {
            if (!activating) {
                deactivateMatch(match);
            } else {
                reactivateMatch(match);
            }
            matchRepository.save(match);
        }
        return user.isActive();
    }

    private void deactivateMatch(Match match) {
        if (Boolean.TRUE.equals(match.getActive())) {
            match.setActiveBeforeUserDeactivation(true);
            match.setActive(false);
            Chat chat = match.getChat();
            if (chat != null) {
                chat.setActiveBeforeUserDeactivation(true);
                chat.setActive(false);
                chatRepository.save(chat);
            }
        }
    }

    private void reactivateMatch(Match match) {
        if (Boolean.TRUE.equals(match.getActiveBeforeUserDeactivation())
                && match.getUser1().isActive() && match.getUser2().isActive()) {
            match.setActive(true);
            match.setActiveBeforeUserDeactivation(false);
            Chat chat = match.getChat();
            if (chat != null) {
                chat.setActive(true);
                chat.setActiveBeforeUserDeactivation(false);
                chatRepository.save(chat);
            }
        }
    }
}
