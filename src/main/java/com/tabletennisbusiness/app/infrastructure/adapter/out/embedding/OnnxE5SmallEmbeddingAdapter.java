package com.tabletennisbusiness.app.infrastructure.adapter.out.embedding;

import com.tabletennisbusiness.app.domain.port.out.TextEmbeddingPort;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.e5smallv2q.E5SmallV2QuantizedEmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OnnxE5SmallEmbeddingAdapter implements TextEmbeddingPort {

    private static final Logger log = LoggerFactory.getLogger(OnnxE5SmallEmbeddingAdapter.class);
    private static final int DIMENSIONS = 384;

    private final boolean enabled;
    private volatile EmbeddingModel model;
    private volatile boolean failed;

    public OnnxE5SmallEmbeddingAdapter(
            @Value("${app.search.embeddings.enabled:true}") boolean enabled
    ) {
        this.enabled = enabled;
    }

    @Override
    public boolean isEnabled() {
        return enabled && !failed;
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    @Override
    public float[] embedQuery(String queryText) {
        if (!isEnabled() || queryText == null || queryText.isBlank()) return new float[0];
        return embed("query: " + queryText.trim());
    }

    @Override
    public float[] embedPassage(String passageText) {
        if (!isEnabled() || passageText == null || passageText.isBlank()) return new float[0];
        return embed("passage: " + passageText.trim());
    }

    private float[] embed(String text) {
        EmbeddingModel m = getOrInitModel();
        if (m == null) return new float[0];
        try {
            return m.embed(text).content().vector();
        } catch (Exception ex) {
            log.warn("ONNX embedding inference failed: {}", ex.getMessage());
            return new float[0];
        }
    }

    private EmbeddingModel getOrInitModel() {
        if (model != null || failed) return model;
        synchronized (this) {
            if (model != null || failed) return model;
            try {
                long start = System.currentTimeMillis();
                model = new E5SmallV2QuantizedEmbeddingModel();
                log.info("Loaded local ONNX E5-small-v2 quantized embedding model (384 dims) in {} ms.",
                        System.currentTimeMillis() - start);
            } catch (Throwable ex) {
                failed = true;
                log.error("Failed to initialize local ONNX embedding model; falling back to Level 1 search: {}",
                        ex.getMessage(), ex);
            }
            return model;
        }
    }
}
