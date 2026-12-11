package com.tabletennisbusiness.app.domain.port.out;

public interface TextEmbeddingPort {

    boolean isEnabled();

    int dimensions();

    float[] embedQuery(String queryText);

    float[] embedPassage(String passageText);

    static TextEmbeddingPort disabled() {
        return new TextEmbeddingPort() {
            @Override public boolean isEnabled() { return false; }
            @Override public int dimensions() { return 0; }
            @Override public float[] embedQuery(String queryText) { return new float[0]; }
            @Override public float[] embedPassage(String passageText) { return new float[0]; }
        };
    }
}
