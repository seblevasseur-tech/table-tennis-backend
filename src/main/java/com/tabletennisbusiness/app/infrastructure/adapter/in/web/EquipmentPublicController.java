package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.domain.model.ply.PlyMaterial;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.domain.port.in.RubberAdminUseCase;
import com.tabletennisbusiness.app.domain.port.out.PlyMaterialRepository;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.BladeDetailResponse;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.RubberDetailResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints publics par slug dédiés aux URL partageables (/blade/:slug et /rubber/:slug).
 */
@RestController
@RequestMapping("/api/equipment")
public class EquipmentPublicController {

    private final BladeAdminUseCase bladeUseCase;
    private final RubberAdminUseCase rubberUseCase;
    private final PlyMaterialRepository plyMaterialRepository;

    public EquipmentPublicController(
            BladeAdminUseCase bladeUseCase,
            RubberAdminUseCase rubberUseCase,
            PlyMaterialRepository plyMaterialRepository
    ) {
        this.bladeUseCase = bladeUseCase;
        this.rubberUseCase = rubberUseCase;
        this.plyMaterialRepository = plyMaterialRepository;
    }

    @GetMapping("/blade/{slug}")
    public BladeDetailResponse getBladeBySlug(@PathVariable String slug) {
        List<PlyMaterial> plyCatalog = plyMaterialRepository.findAll();
        return BladeDetailResponse.from(bladeUseCase.getDetailBySlug(slug), plyCatalog);
    }

    @GetMapping("/rubber/{slug}")
    public RubberDetailResponse getRubberBySlug(@PathVariable String slug) {
        return RubberDetailResponse.from(rubberUseCase.getDetailBySlug(slug));
    }
}
