package com.asalkartechworks.himmat.party.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSiteDto {
    private Long id;
    private Long customerId;
    private String customerName;
    private String siteName;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String contactPerson;
    private String contactPhone;
    private String notes;

    @Getter(onMethod_ = @JsonProperty("isActive"))
    @JsonProperty("isActive")
    @JsonAlias({"active", "isActive"})
    private boolean isActive;

    private Long version;
    private Instant createdAt;
    private Instant updatedAt;
}
