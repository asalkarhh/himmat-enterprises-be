package com.asalkartechworks.himmat.party.controller;

import com.asalkartechworks.himmat.common.dto.ApiResponse;
import com.asalkartechworks.himmat.common.dto.PageResponse;
import com.asalkartechworks.himmat.party.dto.CreateSupplierRequest;
import com.asalkartechworks.himmat.party.dto.SupplierDto;
import com.asalkartechworks.himmat.party.dto.UpdateSupplierRequest;
import com.asalkartechworks.himmat.party.service.SupplierService;
import com.asalkartechworks.himmat.security.UserPrincipal;
import com.asalkartechworks.himmat.shared.idempotency.service.IdempotencyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/suppliers")
@RequiredArgsConstructor
@Tag(name = "Suppliers", description = "Supplier master data management endpoints")
@SecurityRequirement(name = "Bearer Authentication")
public class SupplierController {

    private final SupplierService supplierService;
    private final IdempotencyService idempotencyService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('SUPPLIER:READ', 'SUPPLIER_READ', 'PURCHASE:READ', 'PURCHASE_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "List suppliers", description = "Paginated list of vendor suppliers with search and active status filters")
    public ResponseEntity<PageResponse<SupplierDto>> getSuppliers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        Page<SupplierDto> page = supplierService.getSuppliers(search, isActive, pageable);
        return ResponseEntity.ok(PageResponse.from(page));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('SUPPLIER:READ', 'SUPPLIER_READ', 'PURCHASE:READ', 'PURCHASE_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Get supplier by ID", description = "Retrieve a single supplier by unique identifier")
    public ResponseEntity<ApiResponse<SupplierDto>> getSupplierById(@PathVariable Long id) {
        SupplierDto dto = supplierService.getSupplierById(id);
        return ResponseEntity.ok(ApiResponse.of(dto));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('SUPPLIER:WRITE', 'SUPPLIER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Create supplier", description = "Create a new supplier master record with unique supplier code")
    public ResponseEntity<ApiResponse<SupplierDto>> createSupplier(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateSupplierRequest request) {
        SupplierDto created = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "POST",
                "/api/v1/suppliers",
                request,
                SupplierDto.class,
                () -> supplierService.createSupplier(request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(created));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('SUPPLIER:WRITE', 'SUPPLIER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Update supplier", description = "Update supplier details with optimistic expectedVersion check")
    public ResponseEntity<ApiResponse<SupplierDto>> updateSupplier(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody UpdateSupplierRequest request) {
        SupplierDto updated = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "PATCH",
                "/api/v1/suppliers/" + id,
                request,
                SupplierDto.class,
                () -> supplierService.updateSupplier(id, request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.ok(ApiResponse.of(updated));
    }
}
