package com.example.be_web_admin.security.totp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class TotpVerifierTest {

    private static final String SECRET = "JBSWY3DPEHPK3PXP"; // Base32 for "Hello!"
    private static final int PERIOD = 30;
    private static final int DIGITS = 6;
    private static final String ALGO = "HmacSHA1";

    @Test
    @DisplayName("Should generate valid TOTP code")
    void generateCode() {
        byte[] key = TotpVerifier.base32Decode(SECRET);
        String code = TotpVerifier.generate(key, 1000000, DIGITS, ALGO);
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(code.matches("\\d{6}"));
    }

    @Test
    @DisplayName("Should verify valid TOTP code within window")
    void verifyValidCode() {
        long now = Instant.now().getEpochSecond();
        byte[] key = TotpVerifier.base32Decode(SECRET);
        String code = TotpVerifier.generate(key, now / PERIOD, DIGITS, ALGO);

        assertTrue(TotpVerifier.verify(SECRET, code, PERIOD, DIGITS, ALGO, 1, now));
    }

    @Test
    @DisplayName("Should verify code with clock drift (offset -1)")
    void verifyWithDrift() {
        long now = Instant.now().getEpochSecond();
        byte[] key = TotpVerifier.base32Decode(SECRET);
        String pastCode = TotpVerifier.generate(key, (now / PERIOD) - 1, DIGITS, ALGO);

        assertTrue(TotpVerifier.verify(SECRET, pastCode, PERIOD, DIGITS, ALGO, 1, now));
    }

    @Test
    @DisplayName("Should reject invalid code")
    void rejectInvalidCode() {
        long now = Instant.now().getEpochSecond();
        assertFalse(TotpVerifier.verify(SECRET, "123456", PERIOD, DIGITS, ALGO, 1, now));
    }

    @Test
    @DisplayName("Should reject malformed code")
    void rejectMalformedCode() {
        long now = Instant.now().getEpochSecond();
        assertFalse(TotpVerifier.verify(SECRET, "abc", PERIOD, DIGITS, ALGO, 1, now));
        assertFalse(TotpVerifier.verify(SECRET, "1234567", PERIOD, DIGITS, ALGO, 1, now));
    }
}
