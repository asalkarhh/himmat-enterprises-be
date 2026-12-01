package com.asalkartechworks.himmat.expense.dto;

import com.asalkartechworks.himmat.expense.model.ExpenseCategory;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateExpenseRequest {

    private LocalDate expenseDate;

    @NotNull(message = "Expense category is required")
    private ExpenseCategory category;

    private String description;

    @JsonIgnore
    @AssertTrue(message = "Description is required when category is Other")
    public boolean isDescriptionValidForCategory() {
        return category != ExpenseCategory.OTHER || (description != null && !description.isBlank());
    }

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 16, fraction = 2, message = "Amount format invalid")
    private BigDecimal amount;

    @NotEmpty(message = "At least one payment component is required")
    @Valid
    private List<ExpenseComponentDto> components;

    private String externalReference;

    private String notes;
}
