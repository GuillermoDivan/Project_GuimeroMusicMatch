package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.application.helpers.location.GeographicPairService;
import com.guimero.musicmatch.application.helpers.location.LocationCleanup;
import com.guimero.musicmatch.application.helpers.location.LocationService;
import com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository;
import com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.guimero.musicmatch.domain.dtos.match.MatchCreateDto;
import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.entities.AlgorithmResult;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MatchAlgorithmService;
import com.guimero.musicmatch.domain.services.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MatchAlgorithmServiceImpl implements MatchAlgorithmService {

    public final UserRepository userRepository;
    public final MatchService matchService;
    private final LocationService locations;
    private final LocationCleanup cleanup;
    private final GeographicPairService pairs;
    private final MatchPreferencesRepository preferences;

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public List<MatchReadDto> generateAlgorithm(Long userId) {
        cleanup.requireReady();
        var preference = preferences.findByUserId(userId).orElse(null);
        if (preference == null || preference.getDistance() == null) {
            throw new GeographyRequiredException("DISTANCE_REQUIRED");
        }
        if (!locations.get(userId).status().available()) {
            throw new GeographyRequiredException("LOCATION_REQUIRED");
        }
        List<MatchReadDto> result = new ArrayList<>();
        List<AlgorithmResult> algorithmResults = userRepository.generateAlgorithm(userId);
        for (AlgorithmResult algorithmResult : algorithmResults) {
                var matchCreateDto = new MatchCreateDto(
                        algorithmResult.compatibilityPercentage().floatValue(),
                        algorithmResult.user1(),
                        algorithmResult.user2());
                if (matchService.existsBetween(matchCreateDto.user1(), matchCreateDto.user2())) {
                    continue;
                }
                pairs.createIfEligible(matchCreateDto).ifPresent(result::add);
        }


        return result;
    }
}
