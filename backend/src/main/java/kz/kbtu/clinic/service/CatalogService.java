package kz.kbtu.clinic.service;

import jakarta.persistence.criteria.Predicate;
import kz.kbtu.clinic.dto.CatalogDtos.*;
import kz.kbtu.clinic.entity.ClinicService;
import kz.kbtu.clinic.entity.ServiceCategory;
import kz.kbtu.clinic.exception.ApiException;
import kz.kbtu.clinic.repository.AppointmentRepository;
import kz.kbtu.clinic.repository.ClinicServiceRepository;
import kz.kbtu.clinic.repository.ServiceCategoryRepository;
import kz.kbtu.clinic.security.AuthUser;
import kz.kbtu.clinic.util.PageRequests;
import kz.kbtu.clinic.util.PageResponse;
import kz.kbtu.clinic.util.Texts;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Price list: categories and services. */
@Service
public class CatalogService {

    public static final Map<String, String> SORT = Map.of(
            "name", "name", "price", "price", "duration", "durationMinutes", "createdAt", "createdAt");

    private final ServiceCategoryRepository categories;
    private final ClinicServiceRepository services;
    private final AppointmentRepository appointments;
    private final AuditService audit;

    public CatalogService(ServiceCategoryRepository categories, ClinicServiceRepository services,
                          AppointmentRepository appointments, AuditService audit) {
        this.categories = categories;
        this.services = services;
        this.appointments = appointments;
        this.audit = audit;
    }

    // ---------- categories ----------

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategories(Long clinicId) {
        return categories.findByClinicIdOrderBySortOrderAscNameAsc(clinicId).stream().map(CatalogService::toDto).toList();
    }

    @Transactional
    public CategoryDto createCategory(AuthUser user, CategoryRequest req) {
        String name = req.name().trim();
        if (categories.existsByClinicIdAndNameIgnoreCase(user.clinicId(), name)) throw ApiException.conflict("A category with this name already exists");
        ServiceCategory c = new ServiceCategory();
        c.setClinicId(user.clinicId());
        c.setName(name);
        c.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        c = categories.save(c);
        audit.record(user, "CREATE", "CATEGORY", c.getId(), c.getName());
        return toDto(c);
    }

    @Transactional
    public CategoryDto updateCategory(AuthUser user, Long id, CategoryRequest req) {
        ServiceCategory c = findCategory(user.clinicId(), id);
        String name = req.name().trim();
        if (!name.equalsIgnoreCase(c.getName()) && categories.existsByClinicIdAndNameIgnoreCase(user.clinicId(), name)) {
            throw ApiException.conflict("A category with this name already exists");
        }
        c.setName(name);
        if (req.sortOrder() != null) c.setSortOrder(req.sortOrder());
        audit.record(user, "UPDATE", "CATEGORY", c.getId(), c.getName());
        return toDto(c);
    }

    @Transactional
    public void deleteCategory(AuthUser user, Long id) {
        ServiceCategory c = findCategory(user.clinicId(), id);
        if (services.countByCategory(id) > 0) throw ApiException.conflict("The category still contains services. Move or delete them first.");
        categories.delete(c);
        audit.record(user, "DELETE", "CATEGORY", id, c.getName());
    }

    // ---------- services ----------

    @Transactional(readOnly = true)
    public PageResponse<ServiceDto> listServices(Long clinicId, String q, Long categoryId, Boolean active,
                                                 BigDecimal minPrice, BigDecimal maxPrice,
                                                 Integer page, Integer size, String sort) {
        Specification<ClinicService> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("clinicId"), clinicId));
            if (categoryId != null) p.add(cb.equal(root.get("category").get("id"), categoryId));
            if (active != null) p.add(cb.equal(root.get("active"), active));
            if (minPrice != null) p.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("price"), minPrice));
            if (maxPrice != null) p.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("price"), maxPrice));
            if (q != null && !q.isBlank()) {
                String like = Texts.likeContains(q);
                p.add(cb.or(cb.like(cb.lower(root.get("name")), like, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("description"), "")), like, '\\')));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequests.of(page, size, sort, SORT, Sort.by("name").and(Sort.by("id")));
        return PageResponse.of(services.findAll(spec, pageable), Mapper::service);
    }

    @Transactional(readOnly = true)
    public ServiceDto getService(Long clinicId, Long id) {
        return Mapper.service(findService(clinicId, id));
    }

    @Transactional
    public ServiceDto createService(AuthUser user, ServiceRequest req) {
        ClinicService s = new ClinicService();
        s.setClinicId(user.clinicId());
        apply(s, req, user.clinicId());
        s = services.save(s);
        audit.record(user, "CREATE", "SERVICE", s.getId(), s.getName());
        return Mapper.service(s);
    }

    @Transactional
    public ServiceDto updateService(AuthUser user, Long id, ServiceRequest req) {
        ClinicService s = findService(user.clinicId(), id);
        apply(s, req, user.clinicId());
        audit.record(user, "UPDATE", "SERVICE", s.getId(), s.getName());
        return Mapper.service(s);
    }

    @Transactional
    public void deleteService(AuthUser user, Long id) {
        ClinicService s = findService(user.clinicId(), id);
        if (appointments.countByServiceId(id) > 0) {
            throw ApiException.conflict("The service is used in appointments. Deactivate it instead of deleting.");
        }
        services.delete(s);
        audit.record(user, "DELETE", "SERVICE", id, s.getName());
    }

    public ClinicService findService(Long clinicId, Long id) {
        return services.findByIdAndClinicId(id, clinicId).orElseThrow(() -> ApiException.notFound("Service"));
    }

    private ServiceCategory findCategory(Long clinicId, Long id) {
        return categories.findByIdAndClinicId(id, clinicId).orElseThrow(() -> ApiException.notFound("Category"));
    }

    private void apply(ClinicService s, ServiceRequest req, Long clinicId) {
        s.setCategory(req.categoryId() == null ? null : findCategory(clinicId, req.categoryId()));
        s.setName(req.name().trim());
        s.setDescription(Texts.trimToNull(req.description()));
        s.setPrice(req.price());
        s.setDurationMinutes(req.durationMinutes());
        if (req.active() != null) s.setActive(req.active());
    }

    private static CategoryDto toDto(ServiceCategory c) {
        return new CategoryDto(c.getId(), c.getName(), c.getSortOrder());
    }
}
