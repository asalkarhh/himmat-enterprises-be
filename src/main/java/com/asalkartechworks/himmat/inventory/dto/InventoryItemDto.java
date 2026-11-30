package com.asalkartechworks.himmat.inventory.dto;

import com.asalkartechworks.himmat.catalog.model.PricingMethod;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemDto {

    private Long variantId;
    private Long productId;
    private String productName;
    private Long brandId;
    private String brandName;
    private Long categoryId;
    private String categoryName;
    private Long subcategoryId;
    private String subcategoryName;
    private String sku;
    private String sizeLabel;
    private PricingMethod pricingMethod;
    private BigDecimal mrpInclTax;
    private BigDecimal fixedPriceInclTax;
    private Integer quantityOnHand;
    private Integer lowStockThreshold;
    @Getter(onMethod_ = @JsonProperty("isLowStock"))
    @JsonProperty("isLowStock")
    @JsonAlias({"lowStock", "isLowStock"})
    private boolean isLowStock;

    private boolean openingConfirmed;
    private Long version;

    @Getter(onMethod_ = @JsonProperty("isActive"))
    @JsonProperty("isActive")
    @JsonAlias({"active", "isActive"})
    private boolean isActive;
    private Instant updatedAt;
}
