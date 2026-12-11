package com.tabletennisbusiness.app.domain.port.out;

import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;

import java.util.List;

public interface PlyMaterialRepository {

    List<PlyMaterial> findAll();

    List<PlyMaterial> saveAll(List<PlyMaterial> materials);

    long count();

    static PlyMaterialRepository empty() {
        return new PlyMaterialRepository() {
            @Override public List<PlyMaterial> findAll() { return List.of(); }
            @Override public List<PlyMaterial> saveAll(List<PlyMaterial> m) { return m; }
            @Override public long count() { return 0; }
        };
    }
}
