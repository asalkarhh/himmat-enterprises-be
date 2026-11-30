package com.asalkartechworks.himmat.party.service;

import com.asalkartechworks.himmat.common.errors.ResourceNotFoundException;
import com.asalkartechworks.himmat.common.errors.StaleVersionException;
import com.asalkartechworks.himmat.common.time.BusinessClock;
import com.asalkartechworks.himmat.party.dto.CreateSupplierRequest;
import com.asalkartechworks.himmat.party.dto.SupplierDto;
import com.asalkartechworks.himmat.party.dto.UpdateSupplierRequest;
import com.asalkartechworks.himmat.party.model.Supplier;
import com.asalkartechworks.himmat.party.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupplierService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "supplierCode", "name", "contactPerson", "city", "isActive", "createdAt", "updatedAt");

    private final SupplierRepository supplierRepository;
    private final BusinessClock businessClock;

    @Transactional(readOnly = true)
    public Page<SupplierDto> getSuppliers(String search, Boolean isActive, Pageable pageable) {
        Pageable sanitized = sanitizePageable(pageable);
        return supplierRepository.searchSuppliers(search, isActive, sanitized).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public SupplierDto getSupplierById(Long id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", String.valueOf(id)));
        return toDto(supplier);
    }

    @Transactional
    public SupplierDto createSupplier(CreateSupplierRequest request, Long currentActorId) {
        String trimmedName = request.getName().trim();
        Instant now = businessClock.now();
        Long nextSeq = supplierRepository.getNextSupplierSequence();
        String supplierCode = String.format("SUP-%05d", nextSeq);

        Supplier supplier = Supplier.builder()
                .supplierCode(supplierCode)
                .name(trimmedName)
                .normalizedName(trimmedName.toLowerCase())
                .contactPerson(request.getContactPerson() != null && !request.getContactPerson().isBlank() ? request.getContactPerson().trim() : null)
                .phone(request.getPhone() != null && !request.getPhone().isBlank() ? request.getPhone().trim() : null)
                .email(request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null)
                .gstin(request.getGstin() != null && !request.getGstin().isBlank() ? request.getGstin().trim().toUpperCase() : null)
                .addressLine1(request.getAddressLine1() != null ? request.getAddressLine1().trim() : null)
                .addressLine2(request.getAddressLine2() != null ? request.getAddressLine2().trim() : null)
                .city(request.getCity() != null ? request.getCity().trim() : null)
                .state(request.getState() != null ? request.getState().trim() : null)
                .postalCode(request.getPostalCode() != null ? request.getPostalCode().trim() : null)
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .isActive(true)
                .version(0L)
                .createdAt(now)
                .updatedAt(now)
                .createdBy(currentActorId)
                .updatedBy(currentActorId)
                .build();

        Supplier saved = supplierRepository.save(supplier);
        log.info("Created supplier ID: {} with code: {}", saved.getId(), saved.getSupplierCode());
        return toDto(saved);
    }

    @Transactional
    public SupplierDto updateSupplier(Long id, UpdateSupplierRequest request, Long currentActorId) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", String.valueOf(id)));

        if (!supplier.getVersion().equals(request.getExpectedVersion())) {
            throw new StaleVersionException("The record changed. Reload before editing.", supplier.getVersion());
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            supplier.setName(request.getName().trim());
            supplier.setNormalizedName(request.getName().trim().toLowerCase());
        }
        if (request.getContactPerson() != null) {
            supplier.setContactPerson(request.getContactPerson().isBlank() ? null : request.getContactPerson().trim());
        }
        if (request.getPhone() != null) {
            supplier.setPhone(request.getPhone().isBlank() ? null : request.getPhone().trim());
        }
        if (request.getEmail() != null) {
            supplier.setEmail(request.getEmail().isBlank() ? null : request.getEmail().trim().toLowerCase());
        }
        if (request.getGstin() != null) {
            supplier.setGstin(request.getGstin().isBlank() ? null : request.getGstin().trim().toUpperCase());
        }
        if (request.getAddressLine1() != null) {
            supplier.setAddressLine1(request.getAddressLine1().isBlank() ? null : request.getAddressLine1().trim());
        }
        if (request.getAddressLine2() != null) {
            supplier.setAddressLine2(request.getAddressLine2().isBlank() ? null : request.getAddressLine2().trim());
        }
        if (request.getCity() != null) {
            supplier.setCity(request.getCity().isBlank() ? null : request.getCity().trim());
        }
        if (request.getState() != null) {
            supplier.setState(request.getState().isBlank() ? null : request.getState().trim());
        }
        if (request.getPostalCode() != null) {
            supplier.setPostalCode(request.getPostalCode().isBlank() ? null : request.getPostalCode().trim());
        }
        if (request.getNotes() != null) {
            supplier.setNotes(request.getNotes().isBlank() ? null : request.getNotes().trim());
        }
        if (request.getIsActive() != null) {
            supplier.setActive(request.getIsActive());
        }

        supplier.setUpdatedAt(businessClock.now());
        supplier.setUpdatedBy(currentActorId);

        Supplier saved = supplierRepository.save(supplier);
        log.info("Updated supplier ID: {} version: {}", saved.getId(), saved.getVersion());
        return toDto(saved);
    }

    public SupplierDto toDto(Supplier supplier) {
        return SupplierDto.builder()
                .id(supplier.getId())
                .supplierCode(supplier.getSupplierCode())
                .name(supplier.getName())
                .contactPerson(supplier.getContactPerson())
                .phone(supplier.getPhone())
                .email(supplier.getEmail())
                .gstin(supplier.getGstin())
                .addressLine1(supplier.getAddressLine1())
                .addressLine2(supplier.getAddressLine2())
                .city(supplier.getCity())
                .state(supplier.getState())
                .postalCode(supplier.getPostalCode())
                .notes(supplier.getNotes())
                .isActive(supplier.isActive())
                .version(supplier.getVersion())
                .createdAt(supplier.getCreatedAt())
                .updatedAt(supplier.getUpdatedAt())
                .build();
    }

    private Pageable sanitizePageable(Pageable pageable) {
        int page = Math.max(pageable.getPageNumber(), 0);
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        if (pageable.getSort().isSorted()) {
            for (Sort.Order order : pageable.getSort()) {
                if (ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                    sort = Sort.by(order.getDirection(), order.getProperty()).and(Sort.by(Sort.Direction.ASC, "id"));
                    break;
                }
            }
        }
        return PageRequest.of(page, size, sort);
    }
}
