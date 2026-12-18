package kz.kbtu.clinic.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.clinic.dto.CatalogDtos.*;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.service.CatalogService;
import kz.kbtu.clinic.util.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Services & prices")
public class CatalogController {

    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @Operation(summary = "List service categories")
    @GetMapping("/service-categories")
    public List<CategoryDto> categories(@AuthenticationPrincipal AuthUser user) {
        return catalog.listCategories(user.clinicId());
    }

    @Operation(summary = "Create a category (owner, admin)")
    @PostMapping("/service-categories")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto createCategory(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody CategoryRequest req) {
        return catalog.createCategory(user, req);
    }

    @Operation(summary = "Rename or reorder a category (owner, admin)")
    @PutMapping("/service-categories/{id}")
    @PreAuthorize(Perm.MANAGER)
    public CategoryDto updateCategory(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                      @Valid @RequestBody CategoryRequest req) {
        return catalog.updateCategory(user, id, req);
    }

    @Operation(summary = "Delete an empty category (owner, admin)")
    @DeleteMapping("/service-categories/{id}")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        catalog.deleteCategory(user, id);
    }

    @Operation(summary = "List services. Filters: q, categoryId, active, minPrice, maxPrice. Sort: name, price, duration, createdAt")
    @GetMapping("/services")
    public PageResponse<ServiceDto> services(@AuthenticationPrincipal AuthUser user,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(required = false) Long categoryId,
                                             @RequestParam(required = false) Boolean active,
                                             @RequestParam(required = false) BigDecimal minPrice,
                                             @RequestParam(required = false) BigDecimal maxPrice,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size,
                                             @RequestParam(required = false) String sort) {
        return catalog.listServices(user.clinicId(), q, categoryId, active, minPrice, maxPrice, page, size, sort);
    }

    @Operation(summary = "Get one service")
    @GetMapping("/services/{id}")
    public ServiceDto service(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return catalog.getService(user.clinicId(), id);
    }

    @Operation(summary = "Create a service (owner, admin)")
    @PostMapping("/services")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceDto createService(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ServiceRequest req) {
        return catalog.createService(user, req);
    }

    @Operation(summary = "Update a service (owner, admin)")
    @PutMapping("/services/{id}")
    @PreAuthorize(Perm.MANAGER)
    public ServiceDto updateService(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                    @Valid @RequestBody ServiceRequest req) {
        return catalog.updateService(user, id, req);
    }

    @Operation(summary = "Delete a service that was never booked (owner, admin)")
    @DeleteMapping("/services/{id}")
    @PreAuthorize(Perm.MANAGER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteService(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        catalog.deleteService(user, id);
    }
}
