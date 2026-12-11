package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.application.service.EquipmentEmbeddingIndexer;
import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.blade.BladeId;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.in.BladeAdminUseCase;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.BladeDetailResponse;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.BladeSummaryResponse;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.SaveBladeRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/blades")
public class AdminBladeController {

    private final BladeAdminUseCase bladeAdminUseCase;
    private final AuthRequestContext authContext;
    private final EquipmentEmbeddingIndexer embeddingIndexer;

    public AdminBladeController(
            BladeAdminUseCase bladeAdminUseCase,
            AuthRequestContext authContext,
            EquipmentEmbeddingIndexer embeddingIndexer
    ) {
        this.bladeAdminUseCase = bladeAdminUseCase;
        this.authContext = authContext;
        this.embeddingIndexer = embeddingIndexer;
    }

    @GetMapping
    public PageResult<BladeSummaryResponse> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) EquipmentCategory category,
            @RequestParam(required = false) BladeConstruction construction,
            @RequestParam(required = false) Integer maxWeightGrams,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResult<BladeAdminUseCase.BladeListItem> result = bladeAdminUseCase.search(
                new BladeAdminUseCase.BladeSearchQuery(query, brand, category, construction, maxWeightGrams, page, size)
        );
        return new PageResult<>(
                result.items().stream().map(BladeSummaryResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()
        );
    }

    @GetMapping("/brands")
    public List<String> listBrands() {
        return bladeAdminUseCase.listBrands();
    }

    @GetMapping("/{id}")
    public BladeDetailResponse getDetail(@PathVariable UUID id) {
        return BladeDetailResponse.from(bladeAdminUseCase.getDetail(BladeId.of(id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BladeDetailResponse create(HttpServletRequest httpRequest, @RequestBody SaveBladeRequest request) {
        authContext.requireRole(httpRequest, UserRole.REVIEWER);
        BladeAdminUseCase.BladeDetail saved = bladeAdminUseCase.save(request.toCommand(null));
        embeddingIndexer.reindexBladeAsync(saved.blade().id());
        return BladeDetailResponse.from(saved);
    }

    @PutMapping("/{id}")
    public BladeDetailResponse update(HttpServletRequest httpRequest, @PathVariable UUID id, @RequestBody SaveBladeRequest request) {
        authContext.requireRole(httpRequest, UserRole.REVIEWER);
        BladeAdminUseCase.BladeDetail saved = bladeAdminUseCase.save(request.toCommand(id));
        embeddingIndexer.reindexBladeAsync(saved.blade().id());
        return BladeDetailResponse.from(saved);
    }
}
