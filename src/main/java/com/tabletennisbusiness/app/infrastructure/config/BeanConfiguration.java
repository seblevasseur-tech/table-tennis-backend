package com.tabletennisbusiness.app.infrastructure.config;

import com.tabletennisbusiness.app.application.service.AuthApplicationService;
import com.tabletennisbusiness.app.application.service.BladeApplicationService;
import com.tabletennisbusiness.app.application.service.DiscoveryApplicationService;
import com.tabletennisbusiness.app.application.service.EquipmentEmbeddingIndexer;
import com.tabletennisbusiness.app.application.service.MatchHistoryApplicationService;
import com.tabletennisbusiness.app.application.service.ProPlayerApplicationService;
import com.tabletennisbusiness.app.application.service.RubberApplicationService;
import com.tabletennisbusiness.app.application.service.StatsApplicationService;
import com.tabletennisbusiness.app.application.service.UserAdminApplicationService;
import com.tabletennisbusiness.app.domain.port.in.AuthUseCase;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.in.DiscoverEquipmentCardsUseCase;
import com.tabletennisbusiness.app.domain.port.in.EquipmentStatsUseCase;
import com.tabletennisbusiness.app.domain.port.in.MatchHistoryUseCase;
import com.tabletennisbusiness.app.domain.port.in.ProPlayerQueryUseCase;
import com.tabletennisbusiness.app.domain.port.in.RubberAdminUseCase;
import com.tabletennisbusiness.app.domain.port.in.UserAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.AuthTokenPort;
import com.tabletennisbusiness.app.domain.port.out.BladeRepository;
import com.tabletennisbusiness.app.domain.port.out.EquipmentVectorIndexPort;
import com.tabletennisbusiness.app.domain.port.out.ExpertReviewRepository;
import com.tabletennisbusiness.app.domain.port.out.PasswordHasherPort;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.domain.port.out.ProPlayerRepository;
import com.tabletennisbusiness.app.domain.port.out.RubberRepository;
import com.tabletennisbusiness.app.domain.port.out.SavedMatchRepository;
import com.tabletennisbusiness.app.domain.port.out.TextEmbeddingPort;
import com.tabletennisbusiness.app.domain.port.out.UserAccountRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BeanConfiguration {

    @Bean
    public BladeAdminUseCase bladeAdminUseCase(
            BladeRepository bladeRepository,
            ExpertReviewRepository expertReviewRepository
    ) {
        return new BladeApplicationService(bladeRepository, expertReviewRepository);
    }

    @Bean
    public RubberAdminUseCase rubberAdminUseCase(
            RubberRepository rubberRepository,
            ExpertReviewRepository expertReviewRepository
    ) {
        return new RubberApplicationService(rubberRepository, expertReviewRepository);
    }

    @Bean
    public DiscoverEquipmentCardsUseCase discoverEquipmentCardsUseCase(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository expertReviewRepository,
            PlyMaterialRepository plyMaterialRepository,
            TextEmbeddingPort textEmbeddingPort,
            EquipmentVectorIndexPort equipmentVectorIndexPort
    ) {
        return new DiscoveryApplicationService(
                bladeRepository, rubberRepository, expertReviewRepository,
                plyMaterialRepository, textEmbeddingPort, equipmentVectorIndexPort
        );
    }

    @Bean
    public EquipmentEmbeddingIndexer equipmentEmbeddingIndexer(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository expertReviewRepository,
            PlyMaterialRepository plyMaterialRepository,
            TextEmbeddingPort textEmbeddingPort,
            EquipmentVectorIndexPort equipmentVectorIndexPort
    ) {
        return new EquipmentEmbeddingIndexer(
                bladeRepository, rubberRepository, expertReviewRepository,
                plyMaterialRepository, textEmbeddingPort, equipmentVectorIndexPort
        );
    }

    @Bean
    public AuthUseCase authUseCase(
            UserAccountRepository userAccountRepository,
            PasswordHasherPort passwordHasherPort,
            AuthTokenPort authTokenPort
    ) {
        return new AuthApplicationService(userAccountRepository, passwordHasherPort, authTokenPort);
    }

    @Bean
    public UserAdminUseCase userAdminUseCase(UserAccountRepository userAccountRepository) {
        return new UserAdminApplicationService(userAccountRepository);
    }

    @Bean
    public MatchHistoryUseCase matchHistoryUseCase(
            SavedMatchRepository savedMatchRepository,
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository expertReviewRepository
    ) {
        return new MatchHistoryApplicationService(
                savedMatchRepository, bladeRepository, rubberRepository, expertReviewRepository
        );
    }

    @Bean
    public ProPlayerQueryUseCase proPlayerQueryUseCase(
            ProPlayerRepository proPlayerRepository,
            BladeRepository bladeRepository,
            RubberRepository rubberRepository
    ) {
        return new ProPlayerApplicationService(proPlayerRepository, bladeRepository, rubberRepository);
    }

    @Bean
    public EquipmentStatsUseCase equipmentStatsUseCase(
            BladeRepository bladeRepository,
            RubberRepository rubberRepository,
            ExpertReviewRepository expertReviewRepository,
            PlyMaterialRepository plyMaterialRepository,
            ProPlayerRepository proPlayerRepository
    ) {
        return new StatsApplicationService(
                bladeRepository, rubberRepository, expertReviewRepository, plyMaterialRepository, proPlayerRepository
        );
    }
}
