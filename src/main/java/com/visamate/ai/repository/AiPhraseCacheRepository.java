package com.visamate.ai.repository;

import com.visamate.ai.entity.AiPhraseCache;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AiPhraseCacheRepository extends JpaRepository<AiPhraseCache, Long> {

    Optional<AiPhraseCache> findByCacheKeyAndModel(String cacheKey, String model);
}
