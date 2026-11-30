package com.asalkartechworks.himmat.catalog;

import com.asalkartechworks.himmat.billing.dto.InvoiceLineDto;
import com.asalkartechworks.himmat.billing.dto.InvoicePreviewLineDto;
import com.asalkartechworks.himmat.billing.dto.InvoiceRevisionLineDto;
import com.asalkartechworks.himmat.catalog.dto.BrandDto;
import com.asalkartechworks.himmat.catalog.dto.CategoryDto;
import com.asalkartechworks.himmat.catalog.dto.ProductDto;
import com.asalkartechworks.himmat.catalog.dto.ProductVariantDto;
import com.asalkartechworks.himmat.catalog.dto.SubcategoryDto;
import com.asalkartechworks.himmat.catalog.dto.UpdateBrandRequest;
import com.asalkartechworks.himmat.inventory.dto.InventoryItemDto;
import com.asalkartechworks.himmat.party.dto.CustomerDto;
import com.asalkartechworks.himmat.party.dto.CustomerSiteDto;
import com.asalkartechworks.himmat.party.dto.SupplierDto;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogDtoSerializationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
    }

    @Test
    void brandDtoSerializesIsActiveAndDeserializesBothKeys() throws Exception {
        BrandDto dto = BrandDto.builder()
                .id(1L)
                .name("vrfg")
                .isActive(true)
                .version(11L)
                .createdAt(Instant.parse("2026-11-30T10:00:00Z"))
                .updatedAt(Instant.parse("2026-11-30T11:00:00Z"))
                .build();

        String json = objectMapper.writeValueAsString(dto);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.has("isActive")).isTrue();
        assertThat(node.get("isActive").asBoolean()).isTrue();
        assertThat(node.has("active")).isFalse();

        BrandDto fromCurrent = objectMapper.readValue(json, BrandDto.class);
        assertThat(fromCurrent.isActive()).isTrue();

        BrandDto fromLegacyAlias = objectMapper.readValue(
                "{\"id\":1,\"name\":\"vrfg\",\"active\":true,\"version\":11}",
                BrandDto.class
        );
        assertThat(fromLegacyAlias.isActive()).isTrue();
    }

    @Test
    void updateBrandRequestDeserializesIsActiveTrueAndFalse() throws Exception {
        UpdateBrandRequest reqTrue = objectMapper.readValue(
                "{\"expectedVersion\":11,\"name\":\"vrfg\",\"isActive\":true}",
                UpdateBrandRequest.class
        );
        assertThat(reqTrue.getIsActive()).isTrue();

        UpdateBrandRequest reqFalse = objectMapper.readValue(
                "{\"expectedVersion\":11,\"isActive\":false}",
                UpdateBrandRequest.class
        );
        assertThat(reqFalse.getIsActive()).isFalse();
    }

    @Test
    void siblingDtosPreserveIsPrefixPropertyNames() throws Exception {
        JsonNode category = objectMapper.readTree(objectMapper.writeValueAsString(
                CategoryDto.builder().id(1L).name("Pipes").isActive(true).build()));
        assertThat(category.has("isActive")).isTrue();
        assertThat(category.has("active")).isFalse();

        JsonNode subcategory = objectMapper.readTree(objectMapper.writeValueAsString(
                SubcategoryDto.builder().id(1L).name("PVC").isActive(true).build()));
        assertThat(subcategory.has("isActive")).isTrue();
        assertThat(subcategory.has("active")).isFalse();

        JsonNode product = objectMapper.readTree(objectMapper.writeValueAsString(
                ProductDto.builder().id(1L).name("Pipe").isActive(true).build()));
        assertThat(product.has("isActive")).isTrue();
        assertThat(product.has("active")).isFalse();

        JsonNode variant = objectMapper.readTree(objectMapper.writeValueAsString(
                ProductVariantDto.builder().id(1L).sku("SKU-1").isActive(true).build()));
        assertThat(variant.has("isActive")).isTrue();
        assertThat(variant.has("active")).isFalse();

        JsonNode inventory = objectMapper.readTree(objectMapper.writeValueAsString(
                InventoryItemDto.builder().variantId(1L).isLowStock(true).isActive(true).build()));
        assertThat(inventory.has("isLowStock")).isTrue();
        assertThat(inventory.has("lowStock")).isFalse();
        assertThat(inventory.has("isActive")).isTrue();
        assertThat(inventory.has("active")).isFalse();

        JsonNode customer = objectMapper.readTree(objectMapper.writeValueAsString(
                CustomerDto.builder().id(1L).name("Cust").isActive(true).build()));
        assertThat(customer.has("isActive")).isTrue();
        assertThat(customer.has("active")).isFalse();

        JsonNode site = objectMapper.readTree(objectMapper.writeValueAsString(
                CustomerSiteDto.builder().id(1L).siteName("Main").isActive(true).build()));
        assertThat(site.has("isActive")).isTrue();
        assertThat(site.has("active")).isFalse();

        JsonNode supplier = objectMapper.readTree(objectMapper.writeValueAsString(
                SupplierDto.builder().id(1L).name("Supp").isActive(true).build()));
        assertThat(supplier.has("isActive")).isTrue();
        assertThat(supplier.has("active")).isFalse();

        JsonNode invoiceLine = objectMapper.readTree(objectMapper.writeValueAsString(
                InvoiceLineDto.builder().id(1L).isActiveInCurrentRevision(true).isPriceOverridden(true).build()));
        assertThat(invoiceLine.has("isActiveInCurrentRevision")).isTrue();
        assertThat(invoiceLine.has("activeInCurrentRevision")).isFalse();
        assertThat(invoiceLine.has("isPriceOverridden")).isTrue();
        assertThat(invoiceLine.has("priceOverridden")).isFalse();

        JsonNode previewLine = objectMapper.readTree(objectMapper.writeValueAsString(
                InvoicePreviewLineDto.builder().variantId(1L).isPriceOverridden(true).build()));
        assertThat(previewLine.has("isPriceOverridden")).isTrue();
        assertThat(previewLine.has("priceOverridden")).isFalse();

        JsonNode revisionLine = objectMapper.readTree(objectMapper.writeValueAsString(
                InvoiceRevisionLineDto.builder().id(1L).isPriceOverridden(true).build()));
        assertThat(revisionLine.has("isPriceOverridden")).isTrue();
        assertThat(revisionLine.has("priceOverridden")).isFalse();
    }
}
