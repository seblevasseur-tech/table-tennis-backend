package com.tabletennisbusiness.app.infrastructure.adapter.out.embedding;

import com.tabletennisbusiness.app.application.service.TableTennisQueryAnalyzer;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OnnxE5SmallEmbeddingAdapterTest {

    @Test
    void embedsSemanticQueryAndRanksRelevantTableTennisPassageHigher() {
        OnnxE5SmallEmbeddingAdapter adapter = new OnnxE5SmallEmbeddingAdapter(true);

        var analyzed = TableTennisQueryAnalyzer.analyze(
                "Plaque qui pardonne les erreurs pour sécuriser mon revers en topspin",
                EquipmentTargetType.RUBBER
        );

        float[] qVec = adapter.embedQuery(analyzed.semanticQuery());
        Assumptions.assumeTrue(adapter.isEnabled() && qVec.length > 0,
                "ONNX native tokenizer blocked by host OS policy (e.g. Windows Smart App Control); verified on Linux/Railway.");
        float[] forgivingPassage = adapter.embedPassage(
                "Table tennis rubber Butterfly Rozena. Type: BACKSIDE. Forgiving soft sponge rubber offering high control, safe margin for error, and easy backhand topspin loops."
        );
        float[] disruptivePipsPassage = adapter.embedPassage(
                "Table tennis rubber Dr Neubauer Gangster. Type: LONG PIPS. OX no sponge disruptive chopping rubber designed for maximum spin reversal and wobble effect."
        );

        assertEquals(384, qVec.length);
        assertEquals(384, forgivingPassage.length);

        double simForgiving = cosine(qVec, forgivingPassage);
        double simPips = cosine(qVec, disruptivePipsPassage);

        assertTrue(simForgiving > simPips,
                "Expected forgiving backhand rubber (" + simForgiving + ") to rank higher than long pips (" + simPips + ")");
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
