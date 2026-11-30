package com.asalkartechworks.himmat.party.controller;

import com.asalkartechworks.himmat.common.dto.ApiResponse;
import com.asalkartechworks.himmat.common.dto.PageResponse;
import com.asalkartechworks.himmat.party.dto.CreateCustomerRequest;
import com.asalkartechworks.himmat.party.dto.CreateCustomerSiteRequest;
import com.asalkartechworks.himmat.party.dto.CustomerDto;
import com.asalkartechworks.himmat.party.dto.CustomerSiteDto;
import com.asalkartechworks.himmat.party.dto.UpdateCustomerRequest;
import com.asalkartechworks.himmat.party.dto.UpdateCustomerSiteRequest;
import com.asalkartechworks.himmat.party.model.CustomerType;
import com.asalkartechworks.himmat.party.service.CustomerService;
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
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@Tag(name = "Customers", description = "Customer master data and site management endpoints")
@SecurityRequirement(name = "Bearer Authentication")
public class CustomerController {

    private final CustomerService customerService;
    private final IdempotencyService idempotencyService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('CUSTOMER:READ', 'CUSTOMER_READ', 'SALES_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "List customers", description = "Paginated list of customers with search, customerType, and active status filters")
    public ResponseEntity<PageResponse<CustomerDto>> getCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CustomerType customerType,
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        Page<CustomerDto> page = customerService.getCustomers(search, customerType, isActive, pageable);
        return ResponseEntity.ok(PageResponse.from(page));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:READ', 'CUSTOMER_READ', 'SALES_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Get customer by ID", description = "Retrieve a single customer by unique identifier")
    public ResponseEntity<ApiResponse<CustomerDto>> getCustomerById(@PathVariable Long id) {
        CustomerDto dto = customerService.getCustomerById(id);
        return ResponseEntity.ok(ApiResponse.of(dto));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('CUSTOMER:WRITE', 'CUSTOMER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Create customer", description = "Create a new customer master record with unique customer code")
    public ResponseEntity<ApiResponse<CustomerDto>> createCustomer(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateCustomerRequest request) {
        CustomerDto created = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "POST",
                "/api/v1/customers",
                request,
                CustomerDto.class,
                () -> customerService.createCustomer(request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(created));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:WRITE', 'CUSTOMER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Update customer", description = "Update customer details with optimistic expectedVersion check")
    public ResponseEntity<ApiResponse<CustomerDto>> updateCustomer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody UpdateCustomerRequest request) {
        CustomerDto updated = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "PATCH",
                "/api/v1/customers/" + id,
                request,
                CustomerDto.class,
                () -> customerService.updateCustomer(id, request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.ok(ApiResponse.of(updated));
    }

    // --- Customer Sites ---

    @GetMapping("/{customerId}/sites")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:READ', 'CUSTOMER_READ', 'SALES_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "List customer sites", description = "Paginated list of construction/delivery sites for customer")
    public ResponseEntity<PageResponse<CustomerSiteDto>> getSites(
            @PathVariable Long customerId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean isActive,
            @PageableDefault(sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        Page<CustomerSiteDto> page = customerService.getSites(customerId, search, isActive, pageable);
        return ResponseEntity.ok(PageResponse.from(page));
    }

    @GetMapping("/{customerId}/sites/{siteId}")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:READ', 'CUSTOMER_READ', 'SALES_READ', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Get site by ID", description = "Retrieve a single site by ID")
    public ResponseEntity<ApiResponse<CustomerSiteDto>> getSiteById(
            @PathVariable Long customerId,
            @PathVariable Long siteId) {
        CustomerSiteDto dto = customerService.getSiteById(customerId, siteId);
        return ResponseEntity.ok(ApiResponse.of(dto));
    }

    @PostMapping("/{customerId}/sites")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:WRITE', 'CUSTOMER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Create customer site", description = "Add a new construction or delivery site for customer")
    public ResponseEntity<ApiResponse<CustomerSiteDto>> createSite(
            @PathVariable Long customerId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateCustomerSiteRequest request) {
        CustomerSiteDto created = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "POST",
                "/api/v1/customers/" + customerId + "/sites",
                request,
                CustomerSiteDto.class,
                () -> customerService.createSite(customerId, request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(created));
    }

    @PatchMapping("/{customerId}/sites/{siteId}")
    @PreAuthorize("hasAnyAuthority('CUSTOMER:WRITE', 'CUSTOMER_WRITE', 'ROLE_OWNER', 'ROLE_MANAGER')")
    @Operation(summary = "Update customer site", description = "Update site details with optimistic expectedVersion check")
    public ResponseEntity<ApiResponse<CustomerSiteDto>> updateSite(
            @PathVariable Long customerId,
            @PathVariable Long siteId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody UpdateCustomerSiteRequest request) {
        CustomerSiteDto updated = idempotencyService.executeIdempotent(
                idempotencyKey,
                principal != null ? principal.getId() : null,
                "PATCH",
                "/api/v1/customers/" + customerId + "/sites/" + siteId,
                request,
                CustomerSiteDto.class,
                () -> customerService.updateSite(customerId, siteId, request, principal != null ? principal.getId() : null)
        );
        return ResponseEntity.ok(ApiResponse.of(updated));
    }
}
