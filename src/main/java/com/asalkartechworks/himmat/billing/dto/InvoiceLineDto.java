package com.asalkartechworks.himmat.billing.dto;

import com.asalkartechworks.himmat.catalog.model.PricingMethod;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceLineDto {
    private Long id;
    private Long variantId;
    private Integer lineIndex;
    private String productName;
    private String sku;
    private String hsnCode;
    private String sizeLabel;
    private PricingMethod pricingMethod;
    private Integer quantity;
    private BigDecimal baseUnitPrice;
    private BigDecimal discountPct;
    private String discountSource;
    private BigDecimal unitNetPrice;
    private BigDecimal unitTaxablePrice;
    private BigDecimal lineTotal;
    private Integer returnedQuantity;
    private Integer remainingReturnableQuantity;
    @Getter(onMethod_ = @JsonProperty("isActiveInCurrentRevision"))
    @JsonProperty("isActiveInCurrentRevision")
    @JsonAlias({"activeInCurrentRevision", "isActiveInCurrentRevision"})
    private boolean isActiveInCurrentRevision;

    @Getter(onMethod_ = @JsonProperty("isPriceOverridden"))
    @JsonProperty("isPriceOverridden")
    @JsonAlias({"priceOverridden", "isPriceOverridden"})
    private boolean isPriceOverridden;
    private String overrideReason;
    private BigDecimal gstRatePct;
    private BigDecimal taxableAmount;
    private BigDecimal taxAmount;
    private boolean taxBreakdownAvailable;
    private BigDecimal purchaseCostExclTax;
    private boolean costAvailable;
}
