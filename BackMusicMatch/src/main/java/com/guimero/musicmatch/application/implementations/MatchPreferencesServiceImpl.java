package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.mappers.MatchPreferencesMapper;
import com.guimero.musicmatch.domain.dtos.matchpreferences.*;
import com.guimero.musicmatch.domain.entities.MatchPreferences;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MatchPreferencesService;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class MatchPreferencesServiceImpl implements MatchPreferencesService {

    private final MatchPreferencesRepository matchPreferencesRepository;
    private final MatchPreferencesMapper matchPreferencesMapper;

    @Override
    public MatchPreferencesReadDto createMatchPreferences(Long userId,
                                                           MatchPreferencesCreateDto matchPreferencesCreateDto) {
        validateAgeRange(matchPreferencesCreateDto.minAge(), matchPreferencesCreateDto.maxAge());
        MatchPreferences existing = matchPreferencesRepository.findByUserId(userId).orElse(null);
        if (existing != null) {
            return matchPreferencesMapper.convertMatchPreferencesToRead(existing);
        }
        MatchPreferences matchPreferences = matchPreferencesMapper.
                convertCreateToMatchPreferences(matchPreferencesCreateDto);
        matchPreferences.setUserId(userId);
        matchPreferences.setActive(true);
        matchPreferences = matchPreferencesRepository.save(matchPreferences);
        return matchPreferencesMapper.convertMatchPreferencesToRead(matchPreferences);
    }

    @Override
    public MatchPreferencesReadDto findPreferencesByUserId(Long id)
            throws UserNotFoundException {
        MatchPreferences matchPreferences =
                matchPreferencesRepository.findByUserId(id)
                        .orElseThrow( () -> new UserNotFoundException(id));
        return matchPreferencesMapper.convertMatchPreferencesToRead(matchPreferences);
    }

    @Override
    public MatchPreferencesReadDto updateMatchPreferences(
            MatchPreferencesUpdateDto mPUpdateDto)
            throws UserNotFoundException {
        validateAgeRange(mPUpdateDto.minAge(), mPUpdateDto.maxAge());
        MatchPreferences newPreferences =
                matchPreferencesRepository.findByUserId(mPUpdateDto.userId())
                        .orElseThrow( () -> new UserNotFoundException(mPUpdateDto.userId()));
        if(newPreferences.isActive()) {
            if (mPUpdateDto.distance() != null) {
                newPreferences.setDistance(mPUpdateDto.distance());
            }
            if (mPUpdateDto.compatibilityPercentage() != null) {
                newPreferences.setCompatibilityPercentage(
                        mPUpdateDto.compatibilityPercentage());
            }
            newPreferences.setMinAge(mPUpdateDto.minAge());
            newPreferences.setMaxAge(mPUpdateDto.maxAge());
            newPreferences.setFemale(mPUpdateDto.female());
            newPreferences.setMale(mPUpdateDto.male());
            newPreferences.setOther(mPUpdateDto.other());
            newPreferences.setLongTermRelationship(
                    mPUpdateDto.longTermRelationship());
            newPreferences.setJustFriends(
                    mPUpdateDto.justFriends());
            newPreferences.setRightNow(
                    mPUpdateDto.rightNow());
            matchPreferencesRepository.save(newPreferences);
        }
        return matchPreferencesMapper.
                convertMatchPreferencesToRead(newPreferences);
    }

    @Override
    public Boolean toggleMatchPreferences(Long userId)
            throws UserNotFoundException {
        MatchPreferences toggleMP =
                matchPreferencesRepository.findByUserId(userId)
                        .orElseThrow( () -> new UserNotFoundException(userId));
        toggleMP.setActive(!toggleMP.isActive());
        matchPreferencesRepository.save(toggleMP);
        return toggleMP.isActive();
    }

    private void validateAgeRange(int minAge, int maxAge) {
        if (minAge > maxAge) {
            throw new IllegalArgumentException("La edad mínima no puede superar la edad máxima.");
        }
    }
}
