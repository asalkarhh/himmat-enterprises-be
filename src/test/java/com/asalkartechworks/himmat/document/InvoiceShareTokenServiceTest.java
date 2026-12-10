package com.asalkartechworks.himmat.document;

import com.asalkartechworks.himmat.billing.model.InvoiceDisplayFormat;
import com.asalkartechworks.himmat.common.errors.AppException;
import com.asalkartechworks.himmat.document.service.InvoiceShareTokenService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InvoiceShareTokenServiceTest {

    private final InvoiceShareTokenService service =
            new InvoiceShareTokenService("test-secret-key-for-hmac-signing-at-least-32-chars");

    @Test
    void createAndVerifyToken_succeedsForMatchingInvoice() {
        InvoiceShareTokenService.ShareTokenData data = service.createToken(42L, InvoiceDisplayFormat.GST);
        InvoiceDisplayFormat verified = service.verifyToken(42L, data.token());
        assertThat(verified).isEqualTo(InvoiceDisplayFormat.GST);
    }

    @Test
    void verifyToken_rejectsDifferentInvoiceOrTamperedToken() {
        InvoiceShareTokenService.ShareTokenData data = service.createToken(42L, InvoiceDisplayFormat.NORMAL);
        assertThrows(AppException.class, () -> service.verifyToken(99L, data.token()));
        assertThrows(AppException.class, () -> service.verifyToken(42L, data.token() + "tamper"));
    }
}
