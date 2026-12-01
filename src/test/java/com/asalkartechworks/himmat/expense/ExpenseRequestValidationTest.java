package com.asalkartechworks.himmat.expense;

import com.asalkartechworks.himmat.expense.dto.CreateExpenseRequest;
import com.asalkartechworks.himmat.expense.dto.ExpenseComponentDto;
import com.asalkartechworks.himmat.expense.model.ExpenseCategory;
import com.asalkartechworks.himmat.purchase.model.PaymentMethod;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ExpenseRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<ExpenseComponentDto> sampleComponents() {
        return List.of(ExpenseComponentDto.builder()
                .method(PaymentMethod.CASH)
                .amount(new BigDecimal("500.00"))
                .build());
    }

    @Test
    void descriptionIsOptionalForNonOtherCategories() {
        for (ExpenseCategory cat : List.of(
                ExpenseCategory.RENT,
                ExpenseCategory.UTILITIES,
                ExpenseCategory.SALARY,
                ExpenseCategory.TRANSPORT,
                ExpenseCategory.SHOP_OPERATIONS
        )) {
            CreateExpenseRequest req = CreateExpenseRequest.builder()
                    .category(cat)
                    .description(null)
                    .amount(new BigDecimal("500.00"))
                    .components(sampleComponents())
                    .build();
            assertThat(validator.validate(req)).isEmpty();
        }
    }

    @Test
    void descriptionIsRequiredWhenCategoryIsOther() {
        CreateExpenseRequest blankOther = CreateExpenseRequest.builder()
                .category(ExpenseCategory.OTHER)
                .description("   ")
                .amount(new BigDecimal("500.00"))
                .components(sampleComponents())
                .build();
        Set<ConstraintViolation<CreateExpenseRequest>> violations = validator.validate(blankOther);
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage())
                .isEqualTo("Description is required when category is Other");

        CreateExpenseRequest filledOther = CreateExpenseRequest.builder()
                .category(ExpenseCategory.OTHER)
                .description("Miscellaneous hardware supplies")
                .amount(new BigDecimal("500.00"))
                .components(sampleComponents())
                .build();
        assertThat(validator.validate(filledOther)).isEmpty();
    }
}
