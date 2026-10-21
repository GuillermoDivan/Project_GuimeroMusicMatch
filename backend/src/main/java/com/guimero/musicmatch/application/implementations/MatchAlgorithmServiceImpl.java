package com.guimero.musicmatch.application.implementations;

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
    private final com.guimero.musicmatch.application.services.LocationService locations;
    private final com.guimero.musicmatch.application.services.LocationCleanup cleanup;
    private final com.guimero.musicmatch.application.services.GeographicPairService pairs;
    private final com.guimero.musicmatch.domain.repositories.MatchPreferencesRepository preferences;

    @Override
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NEVER)
    public List<MatchReadDto> generateAlgorithm(Long userId) {
        cleanup.requireReady();
        var preference = preferences.findByUserId(userId).orElse(null);
        if (preference == null || preference.getDistance() == null) {
            throw new com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException("DISTANCE_REQUIRED");
        }
        if (!locations.get(userId).status().available()) {
            throw new com.guimero.musicmatch.infrastructure.errors.GeographyRequiredException("LOCATION_REQUIRED");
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
