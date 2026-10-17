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

    @Override
    public List<MatchReadDto> generateAlgorithm(Long userId) {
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
                var matchRead = matchService.createMatch(matchCreateDto);
                result.add(matchRead);
        }


        return result;
    }
}
