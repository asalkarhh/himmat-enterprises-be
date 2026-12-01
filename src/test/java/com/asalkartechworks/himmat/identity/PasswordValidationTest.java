package com.asalkartechworks.himmat.identity;

import com.asalkartechworks.himmat.identity.dto.ChangePasswordRequest;
import com.asalkartechworks.himmat.identity.dto.CreateUserRequest;
import com.asalkartechworks.himmat.identity.model.UserRole;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void createUserRequest_accepts8CharPasswordAndRejects7Char() {
        CreateUserRequest validReq = CreateUserRequest.builder()
                .username("saurabh.user")
                .displayName("Saurabh")
                .role(UserRole.MANAGER)
                .password("Pass@123")
                .build();
        assertThat(validator.validate(validReq)).isEmpty();

        CreateUserRequest shortReq = CreateUserRequest.builder()
                .username("saurabh.user")
                .displayName("Saurabh")
                .role(UserRole.MANAGER)
                .password("Pass@12")
                .build();
        Set<ConstraintViolation<CreateUserRequest>> violations = validator.validate(shortReq);
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage())
                .isEqualTo("Password must be at least 8 characters long");
    }

    @Test
    void changePasswordRequest_accepts8CharPasswordAndRejects7Char() {
        ChangePasswordRequest validReq = ChangePasswordRequest.builder()
                .currentPassword("OldPass@1")
                .newPassword("Pass@123")
                .build();
        assertThat(validator.validate(validReq)).isEmpty();

        ChangePasswordRequest shortReq = ChangePasswordRequest.builder()
                .currentPassword("OldPass@1")
                .newPassword("Pass@12")
                .build();
        Set<ConstraintViolation<ChangePasswordRequest>> violations = validator.validate(shortReq);
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage())
                .isEqualTo("New password must be at least 8 characters long");
    }
}
