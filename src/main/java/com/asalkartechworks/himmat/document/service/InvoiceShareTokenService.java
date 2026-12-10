package com.asalkartechworks.himmat.document.service;

import com.asalkartechworks.himmat.billing.model.InvoiceDisplayFormat;
import com.asalkartechworks.himmat.common.errors.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

/**
 * Generates and validates HMAC-SHA256 signed tokens for read-only invoice PDF sharing links
 * (e.g., WhatsApp links opened directly by customers without an authenticated session).
 */
@Service
public class InvoiceShareTokenService {

    private static final long DEFAULT_TTL_SECONDS = 30L * 24L * 3600L; // 30 days
    private static final String HMAC_ALG = "HmacSHA256";

    private final byte[] secretBytes;

    public InvoiceShareTokenService(@Value("${app.security.jwt.secret}") String secret) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    }

    public ShareTokenData createToken(Long invoiceId, InvoiceDisplayFormat format) {
        InvoiceDisplayFormat resolvedFormat = format != null ? format : InvoiceDisplayFormat.NORMAL;
        long expiresAt = Instant.now().getEpochSecond() + DEFAULT_TTL_SECONDS;
        String payload = invoiceId + ":" + resolvedFormat.name() + ":" + expiresAt;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = sign(encodedPayload);
        return new ShareTokenData(encodedPayload + "." + signature, Instant.ofEpochSecond(expiresAt));
    }

    public InvoiceDisplayFormat verifyToken(Long expectedInvoiceId, String token) {
        if (token == null || token.isBlank() || !token.contains(".")) {
            throw new AppException("INVALID_SHARE_TOKEN", "Invalid or missing invoice share token.", HttpStatus.FORBIDDEN);
        }
        String[] parts = token.split("\\.", 2);
        if (parts.length != 2) {
            throw new AppException("INVALID_SHARE_TOKEN", "Malformed invoice share token.", HttpStatus.FORBIDDEN);
        }
        String encodedPayload = parts[0];
        String providedSig = parts[1];
        String expectedSig = sign(encodedPayload);

        if (!MessageDigest.isEqual(
                providedSig.getBytes(StandardCharsets.UTF_8),
                expectedSig.getBytes(StandardCharsets.UTF_8))) {
            throw new AppException("INVALID_SHARE_TOKEN", "Invalid invoice share link signature.", HttpStatus.FORBIDDEN);
        }

        String decoded;
        try {
            decoded = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new AppException("INVALID_SHARE_TOKEN", "Malformed invoice share token payload.", HttpStatus.FORBIDDEN);
        }

        String[] fields = decoded.split(":", 3);
        if (fields.length != 3) {
            throw new AppException("INVALID_SHARE_TOKEN", "Invalid invoice share token structure.", HttpStatus.FORBIDDEN);
        }

        try {
            Long tokenInvoiceId = Long.parseLong(fields[0]);
            InvoiceDisplayFormat format = InvoiceDisplayFormat.valueOf(fields[1]);
            long expiresAt = Long.parseLong(fields[2]);

            if (!tokenInvoiceId.equals(expectedInvoiceId)) {
                throw new AppException("INVALID_SHARE_TOKEN", "Share token does not match this invoice.", HttpStatus.FORBIDDEN);
            }
            if (Instant.now().getEpochSecond() > expiresAt) {
                throw new AppException("EXPIRED_SHARE_TOKEN", "This invoice share link has expired.", HttpStatus.FORBIDDEN);
            }
            return format;
        } catch (IllegalArgumentException ex) {
            throw new AppException("INVALID_SHARE_TOKEN", "Invalid invoice share token values.", HttpStatus.FORBIDDEN);
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign invoice share token", e);
        }
    }

    public record ShareTokenData(String token, Instant expiresAt) {}
}
