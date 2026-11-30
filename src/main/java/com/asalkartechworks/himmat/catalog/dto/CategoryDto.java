package com.asalkartechworks.himmat.catalog.dto;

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
public class CategoryDto {
    private Long id;
    private String name;
    private BigDecimal purchaseDiscountPct;
    private BigDecimal salesDiscountPct;

    @Getter(onMethod_ = @JsonProperty("isActive"))
    @JsonProperty("isActive")
    @JsonAlias({"active", "isActive"})
    private boolean isActive;

    private Long version;
    private Instant createdAt;
    private Instant updatedAt;
}
