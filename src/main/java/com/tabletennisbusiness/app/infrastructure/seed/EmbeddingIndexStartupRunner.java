package com.tabletennisbusiness.app.infrastructure.seed;

import com.tabletennisbusiness.app.application.service.EquipmentEmbeddingIndexer;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(20)
@ConditionalOnProperty(name = "app.search.embeddings.index-on-startup", havingValue = "true", matchIfMissing = true)
public class EmbeddingIndexStartupRunner implements ApplicationRunner {

    private final EquipmentEmbeddingIndexer indexer;

    public EmbeddingIndexStartupRunner(EquipmentEmbeddingIndexer indexer) {
        this.indexer = indexer;
    }

    @Override
    public void run(ApplicationArguments args) {
        indexer.reindexMissingOrChangedAsync();
    }
}
