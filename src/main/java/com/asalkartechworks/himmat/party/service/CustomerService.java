package com.asalkartechworks.himmat.party.service;

import com.asalkartechworks.himmat.common.errors.DuplicateResourceException;
import com.asalkartechworks.himmat.common.errors.ResourceNotFoundException;
import com.asalkartechworks.himmat.common.errors.StaleVersionException;
import com.asalkartechworks.himmat.common.time.BusinessClock;
import com.asalkartechworks.himmat.party.dto.CreateCustomerRequest;
import com.asalkartechworks.himmat.party.dto.CreateCustomerSiteRequest;
import com.asalkartechworks.himmat.party.dto.CustomerDto;
import com.asalkartechworks.himmat.party.dto.CustomerSiteDto;
import com.asalkartechworks.himmat.party.dto.UpdateCustomerRequest;
import com.asalkartechworks.himmat.party.dto.UpdateCustomerSiteRequest;
import com.asalkartechworks.himmat.party.model.Customer;
import com.asalkartechworks.himmat.party.model.CustomerSite;
import com.asalkartechworks.himmat.party.model.CustomerType;
import com.asalkartechworks.himmat.party.repository.CustomerRepository;
import com.asalkartechworks.himmat.party.repository.CustomerSiteRepository;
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
public class CustomerService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "customerCode", "name", "customerType", "city", "isActive", "createdAt", "updatedAt");
    private static final Set<String> ALLOWED_SITE_SORT_FIELDS = Set.of("id", "siteName", "city", "isActive", "createdAt", "updatedAt");

    private final CustomerRepository customerRepository;
    private final CustomerSiteRepository customerSiteRepository;
    private final BusinessClock businessClock;

    @Transactional(readOnly = true)
    public Page<CustomerDto> getCustomers(String search, CustomerType customerType, Boolean isActive, Pageable pageable) {
        Pageable sanitized = sanitizePageable(pageable, ALLOWED_SORT_FIELDS);
        return customerRepository.searchCustomers(search, customerType, isActive, sanitized).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomerById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", String.valueOf(id)));
        return toDto(customer);
    }

    @Transactional
    public CustomerDto createCustomer(CreateCustomerRequest request, Long currentActorId) {
        String trimmedName = request.getName().trim();
        Instant now = businessClock.now();
        Long nextSeq = customerRepository.getNextCustomerSequence();
        String customerCode = String.format("CUST-%05d", nextSeq);

        Customer customer = Customer.builder()
                .customerCode(customerCode)
                .customerType(request.getCustomerType())
                .name(trimmedName)
                .normalizedName(trimmedName.toLowerCase())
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

        Customer saved = customerRepository.save(customer);
        log.info("Created customer ID: {} with code: {}", saved.getId(), saved.getCustomerCode());
        return toDto(saved);
    }

    @Transactional
    public CustomerDto updateCustomer(Long id, UpdateCustomerRequest request, Long currentActorId) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", String.valueOf(id)));

        if (!customer.getVersion().equals(request.getExpectedVersion())) {
            throw new StaleVersionException("The record changed. Reload before editing.", customer.getVersion());
        }

        if (request.getCustomerType() != null) {
            customer.setCustomerType(request.getCustomerType());
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            customer.setName(request.getName().trim());
            customer.setNormalizedName(request.getName().trim().toLowerCase());
        }
        if (request.getPhone() != null) {
            customer.setPhone(request.getPhone().isBlank() ? null : request.getPhone().trim());
        }
        if (request.getEmail() != null) {
            customer.setEmail(request.getEmail().isBlank() ? null : request.getEmail().trim().toLowerCase());
        }
        if (request.getGstin() != null) {
            customer.setGstin(request.getGstin().isBlank() ? null : request.getGstin().trim().toUpperCase());
        }
        if (request.getAddressLine1() != null) {
            customer.setAddressLine1(request.getAddressLine1().isBlank() ? null : request.getAddressLine1().trim());
        }
        if (request.getAddressLine2() != null) {
            customer.setAddressLine2(request.getAddressLine2().isBlank() ? null : request.getAddressLine2().trim());
        }
        if (request.getCity() != null) {
            customer.setCity(request.getCity().isBlank() ? null : request.getCity().trim());
        }
        if (request.getState() != null) {
            customer.setState(request.getState().isBlank() ? null : request.getState().trim());
        }
        if (request.getPostalCode() != null) {
            customer.setPostalCode(request.getPostalCode().isBlank() ? null : request.getPostalCode().trim());
        }
        if (request.getNotes() != null) {
            customer.setNotes(request.getNotes().isBlank() ? null : request.getNotes().trim());
        }
        if (request.getIsActive() != null) {
            customer.setActive(request.getIsActive());
        }

        customer.setUpdatedAt(businessClock.now());
        customer.setUpdatedBy(currentActorId);

        Customer saved = customerRepository.save(customer);
        log.info("Updated customer ID: {} version: {}", saved.getId(), saved.getVersion());
        return toDto(saved);
    }

    // --- Customer Sites ---

    @Transactional(readOnly = true)
    public Page<CustomerSiteDto> getSites(Long customerId, String search, Boolean isActive, Pageable pageable) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer", String.valueOf(customerId));
        }
        Pageable sanitized = sanitizePageable(pageable, ALLOWED_SITE_SORT_FIELDS);
        return customerSiteRepository.searchSites(customerId, search, isActive, sanitized).map(this::toSiteDto);
    }

    @Transactional(readOnly = true)
    public CustomerSiteDto getSiteById(Long customerId, Long siteId) {
        CustomerSite site = customerSiteRepository.findByIdAndCustomerId(siteId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("CustomerSite", String.valueOf(siteId)));
        return toSiteDto(site);
    }

    @Transactional
    public CustomerSiteDto createSite(Long customerId, CreateCustomerSiteRequest request, Long currentActorId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", String.valueOf(customerId)));

        String trimmedSiteName = request.getSiteName().trim();
        String normalizedSiteName = trimmedSiteName.toLowerCase();

        if (customerSiteRepository.existsByCustomerIdAndNormalizedSiteName(customerId, normalizedSiteName)) {
            throw new DuplicateResourceException("Customer site with name '" + trimmedSiteName + "' already exists for this customer.");
        }

        Instant now = businessClock.now();
        CustomerSite site = CustomerSite.builder()
                .customer(customer)
                .siteName(trimmedSiteName)
                .normalizedSiteName(normalizedSiteName)
                .addressLine1(request.getAddressLine1() != null ? request.getAddressLine1().trim() : null)
                .addressLine2(request.getAddressLine2() != null ? request.getAddressLine2().trim() : null)
                .city(request.getCity() != null ? request.getCity().trim() : null)
                .state(request.getState() != null ? request.getState().trim() : null)
                .postalCode(request.getPostalCode() != null ? request.getPostalCode().trim() : null)
                .contactPerson(request.getContactPerson() != null ? request.getContactPerson().trim() : null)
                .contactPhone(request.getContactPhone() != null ? request.getContactPhone().trim() : null)
                .notes(request.getNotes() != null ? request.getNotes().trim() : null)
                .isActive(true)
                .version(0L)
                .createdAt(now)
                .updatedAt(now)
                .createdBy(currentActorId)
                .updatedBy(currentActorId)
                .build();

        CustomerSite saved = customerSiteRepository.save(site);
        log.info("Created customer site ID: {} for customer ID: {}", saved.getId(), customerId);
        return toSiteDto(saved);
    }

    @Transactional
    public CustomerSiteDto updateSite(Long customerId, Long siteId, UpdateCustomerSiteRequest request, Long currentActorId) {
        CustomerSite site = customerSiteRepository.findByIdAndCustomerId(siteId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("CustomerSite", String.valueOf(siteId)));

        if (!site.getVersion().equals(request.getExpectedVersion())) {
            throw new StaleVersionException("The record changed. Reload before editing.", site.getVersion());
        }

        if (request.getSiteName() != null && !request.getSiteName().isBlank()) {
            String trimmedSiteName = request.getSiteName().trim();
            String normalizedSiteName = trimmedSiteName.toLowerCase();
            if (customerSiteRepository.existsByCustomerIdAndNormalizedSiteNameAndIdNot(customerId, normalizedSiteName, siteId)) {
                throw new DuplicateResourceException("Customer site with name '" + trimmedSiteName + "' already exists for this customer.");
            }
            site.setSiteName(trimmedSiteName);
            site.setNormalizedSiteName(normalizedSiteName);
        }

        if (request.getAddressLine1() != null) {
            site.setAddressLine1(request.getAddressLine1().isBlank() ? null : request.getAddressLine1().trim());
        }
        if (request.getAddressLine2() != null) {
            site.setAddressLine2(request.getAddressLine2().isBlank() ? null : request.getAddressLine2().trim());
        }
        if (request.getCity() != null) {
            site.setCity(request.getCity().isBlank() ? null : request.getCity().trim());
        }
        if (request.getState() != null) {
            site.setState(request.getState().isBlank() ? null : request.getState().trim());
        }
        if (request.getPostalCode() != null) {
            site.setPostalCode(request.getPostalCode().isBlank() ? null : request.getPostalCode().trim());
        }
        if (request.getContactPerson() != null) {
            site.setContactPerson(request.getContactPerson().isBlank() ? null : request.getContactPerson().trim());
        }
        if (request.getContactPhone() != null) {
            site.setContactPhone(request.getContactPhone().isBlank() ? null : request.getContactPhone().trim());
        }
        if (request.getNotes() != null) {
            site.setNotes(request.getNotes().isBlank() ? null : request.getNotes().trim());
        }
        if (request.getIsActive() != null) {
            site.setActive(request.getIsActive());
        }

        site.setUpdatedAt(businessClock.now());
        site.setUpdatedBy(currentActorId);

        CustomerSite saved = customerSiteRepository.save(site);
        log.info("Updated customer site ID: {} version: {}", saved.getId(), saved.getVersion());
        return toSiteDto(saved);
    }

    public CustomerDto toDto(Customer customer) {
        return CustomerDto.builder()
                .id(customer.getId())
                .customerCode(customer.getCustomerCode())
                .customerType(customer.getCustomerType())
                .name(customer.getName())
                .phone(customer.getPhone())
                .email(customer.getEmail())
                .gstin(customer.getGstin())
                .addressLine1(customer.getAddressLine1())
                .addressLine2(customer.getAddressLine2())
                .city(customer.getCity())
                .state(customer.getState())
                .postalCode(customer.getPostalCode())
                .notes(customer.getNotes())
                .isActive(customer.isActive())
                .version(customer.getVersion())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }

    public CustomerSiteDto toSiteDto(CustomerSite site) {
        return CustomerSiteDto.builder()
                .id(site.getId())
                .customerId(site.getCustomer().getId())
                .customerName(site.getCustomer().getName())
                .siteName(site.getSiteName())
                .addressLine1(site.getAddressLine1())
                .addressLine2(site.getAddressLine2())
                .city(site.getCity())
                .state(site.getState())
                .postalCode(site.getPostalCode())
                .contactPerson(site.getContactPerson())
                .contactPhone(site.getContactPhone())
                .notes(site.getNotes())
                .isActive(site.isActive())
                .version(site.getVersion())
                .createdAt(site.getCreatedAt())
                .updatedAt(site.getUpdatedAt())
                .build();
    }

    private Pageable sanitizePageable(Pageable pageable, Set<String> allowedSortFields) {
        int page = Math.max(pageable.getPageNumber(), 0);
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        if (pageable.getSort().isSorted()) {
            for (Sort.Order order : pageable.getSort()) {
                if (allowedSortFields.contains(order.getProperty())) {
                    sort = Sort.by(order.getDirection(), order.getProperty()).and(Sort.by(Sort.Direction.ASC, "id"));
                    break;
                }
            }
        }
        return PageRequest.of(page, size, sort);
    }
}
