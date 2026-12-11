package com.tabletennisbusiness.app.infrastructure.adapter.in.web;

import com.tabletennisbusiness.app.application.service.EquipmentEmbeddingIndexer;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.PageResult;
import com.tabletennisbusiness.app.domain.model.rubber.RubberId;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;
import com.tabletennisbusiness.app.domain.model.user.UserRole;
import com.tabletennisbusiness.app.domain.port.in.RubberAdminUseCase;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.RubberDetailResponse;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.RubberSummaryResponse;
import com.tabletennisbusiness.app.infrastructure.adapter.in.web.EquipmentWebDtos.SaveRubberRequest;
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
@RequestMapping("/api/admin/rubbers")
public class AdminRubberController {

    private final RubberAdminUseCase rubberAdminUseCase;
    private final AuthRequestContext authContext;
    private final EquipmentEmbeddingIndexer embeddingIndexer;

    public AdminRubberController(
            RubberAdminUseCase rubberAdminUseCase,
            AuthRequestContext authContext,
            EquipmentEmbeddingIndexer embeddingIndexer
    ) {
        this.rubberAdminUseCase = rubberAdminUseCase;
        this.authContext = authContext;
        this.embeddingIndexer = embeddingIndexer;
    }

    @GetMapping
    public PageResult<RubberSummaryResponse> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) RubberType type,
            @RequestParam(required = false) EquipmentCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResult<RubberAdminUseCase.RubberListItem> result = rubberAdminUseCase.search(
                new RubberAdminUseCase.RubberSearchQuery(query, brand, type, category, page, size)
        );
        return new PageResult<>(
                result.items().stream().map(RubberSummaryResponse::from).toList(),
                result.page(),
                result.size(),
                result.totalElements(),
                result.totalPages()
        );
    }

    @GetMapping("/brands")
    public List<String> listBrands() {
        return rubberAdminUseCase.listBrands();
    }

    @GetMapping("/{id}")
    public RubberDetailResponse getDetail(@PathVariable UUID id) {
        return RubberDetailResponse.from(rubberAdminUseCase.getDetail(RubberId.of(id)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RubberDetailResponse create(HttpServletRequest httpRequest, @RequestBody SaveRubberRequest request) {
        authContext.requireRole(httpRequest, UserRole.REVIEWER);
        RubberAdminUseCase.RubberDetail saved = rubberAdminUseCase.save(request.toCommand(null));
        embeddingIndexer.reindexRubberAsync(saved.rubber().id());
        return RubberDetailResponse.from(saved);
    }

    @PutMapping("/{id}")
    public RubberDetailResponse update(HttpServletRequest httpRequest, @PathVariable UUID id, @RequestBody SaveRubberRequest request) {
        authContext.requireRole(httpRequest, UserRole.REVIEWER);
        RubberAdminUseCase.RubberDetail saved = rubberAdminUseCase.save(request.toCommand(id));
        embeddingIndexer.reindexRubberAsync(saved.rubber().id());
        return RubberDetailResponse.from(saved);
    }
}
