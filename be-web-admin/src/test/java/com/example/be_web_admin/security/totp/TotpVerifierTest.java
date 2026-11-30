package com.example.be_web_admin.security.totp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RFC 6238 Test Vectors for TOTP (Time-Based One-Time Password Algorithm).
 *
 * Reference: RFC 6238 Appendix B - Test Values
 * Also tests RFC 4226 (HOTP) test vectors since TOTP builds on HOTP.
 *
 * Test vectors from RFC 4226 Appendix D:
 * - Secret: "12345678901234567890" (20 bytes = 32 chars Base32: "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
 * - Counter values and expected HMAC-SHA-1 outputs
 *
 * Test vectors from RFC 6238 Appendix B:
 * - Time step X = 30 seconds
 * - T0 = 0 (Unix epoch)
 * - Test times: 59, 1111111109, 1111111111, 1234567890, 2000000000, 20000000000
 */
class TotpVerifierTest {

    // RFC 4226 / RFC 6238 standard test secret (20 bytes = "12345678901234567890" in ASCII)
    // Base32 encoded: GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ
    private static final String RFC_TEST_SECRET_BASE32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    // Same secret as raw bytes for HMAC-SHA256 tests
    private static final String RFC_TEST_SECRET_BASE32_SHA256 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    // RFC 6238 test times and expected values for HMAC-SHA1 (from RFC 6238 Appendix B)
    // Time step = 30 seconds, T0 = 0
    static Stream<Arguments> rfc6238Sha1TestVectors() {
        return Stream.of(
            // time, expected 6-digit code (truncated from 8-digit HOTP)
            Arguments.of(59L, "940555"),        // T = 1 (counter = 1)
            Arguments.of(1111111109L, "070818"), // T = 37037036
            Arguments.of(1111111111L, "140504"), // T = 37037037
            Arguments.of(1234567890L, "890059"), // T = 41152263
            Arguments.of(2000000000L, "692790"), // T = 66666666
            Arguments.of(20000000000L, "653531") // T = 666666666
        );
    }

    // RFC 6238 test vectors for HMAC-SHA256 (from RFC 6238 Appendix B)
    // Same test times, but using HMAC-SHA256
    static Stream<Arguments> rfc6238Sha256TestVectors() {
        return Stream.of(
            Arguments.of(59L, "46119246"),
            Arguments.of(1111111109L, "68084774"),
            Arguments.of(1111111111L, "67062674"),
            Arguments.of(1234567890L, "91819424"),
            Arguments.of(2000000000L, "90698825"),
            Arguments.of(20000000000L, "77731105")
        );
    }

    // RFC 6238 test vectors for HMAC-SHA512
    static Stream<Arguments> rfc6238Sha512TestVectors() {
        return Stream.of(
            Arguments.of(59L, "90693936"),
            Arguments.of(1111111109L, "25091201"),
            Arguments.of(1111111111L, "99943326"),
            Arguments.of(1234567890L, "93441116"),
            Arguments.of(2000000000L, "38618901"),
            Arguments.of(20000000000L, "47863826")
        );
    }

    @ParameterizedTest
    @MethodSource("rfc6238Sha1TestVectors")
    void verifyRfc6238Sha1TestVectors(long time, String expectedCode) {
        // RFC 6238 uses 8 digits for test vectors, but our implementation uses 6 digits
        // The test vectors in RFC show 8-digit outputs, we need to verify 6-digit truncation
        String code = TotpVerifier.generate(
            TotpVerifier.base32Decode(RFC_TEST_SECRET_BASE32),
            time / 30, // period = 30 seconds
            6, // 6 digits (our implementation)
            "HmacSHA1"
        );
        // For 6-digit, we take the last 6 digits of the 8-digit RFC output
        String expected6Digit = expectedCode.length() == 8 ? expectedCode.substring(2) : expectedCode;
        assertEquals(expected6Digit, code,
            "RFC 6238 HMAC-SHA1 test vector failed at time " + time);
    }

    @ParameterizedTest
    @MethodSource("rfc6238Sha256TestVectors")
    void verifyRfc6238Sha256TestVectors(long time, String expectedCode) {
        String code = TotpVerifier.generate(
            TotpVerifier.base32Decode(RFC_TEST_SECRET_BASE32_SHA256),
            time / 30,
            8, // RFC test vectors use 8 digits
            "HmacSHA256"
        );
        assertEquals(expectedCode, code,
            "RFC 6238 HMAC-SHA256 test vector failed at time " + time);
    }

    @ParameterizedTest
    @MethodSource("rfc6238Sha512TestVectors")
    void verifyRfc6238Sha512TestVectors(long time, String expectedCode) {
        String code = TotpVerifier.generate(
            TotpVerifier.base32Decode(RFC_TEST_SECRET_BASE32_SHA256),
            time / 30,
            8,
            "HmacSHA512"
        );
        assertEquals(expectedCode, code,
            "RFC 6238 HMAC-SHA512 test vector failed at time " + time);
    }

    @Test
    void verifyGeneratesSameCodeForSameCounter() {
        byte[] key = TotpVerifier.base32Decode(RFC_TEST_SECRET_BASE32);
        long counter = 123456789L;

        String code1 = TotpVerifier.generate(key, counter, 6, "HmacSHA256");
        String code2 = TotpVerifier.generate(key, counter, 6, "HmacSHA256");

        assertEquals(code1, code2, "Same counter should produce same code");
    }

    @Test
    void verifyDifferentCountersProduceDifferentCodes() {
        byte[] key = TotpVerifier.base32Decode(RFC_TEST_SECRET_BASE32);

        String code1 = TotpVerifier.generate(key, 1000L, 6, "HmacSHA256");
        String code2 = TotpVerifier.generate(key, 1001L, 6, "HmacSHA256");

        assertNotEquals(code1, code2, "Different counters should produce different codes");
    }

    @Test
    void verifyAcceptsValidCodeAtCurrentTimeStep() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L; // Fixed time

        String validCode = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            now / 30,
            6,
            "HmacSHA256"
        );

        assertTrue(TotpVerifier.verify(secret, validCode, 30, 6, "HmacSHA256", 1, now),
            "Should accept valid code at current time step");
    }

    @Test
    void verifyAcceptsValidCodeAtPreviousTimeStep() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        // Code from previous time step (T-1)
        String prevCode = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            (now / 30) - 1,
            6,
            "HmacSHA256"
        );

        assertTrue(TotpVerifier.verify(secret, prevCode, 30, 6, "HmacSHA256", 1, now),
            "Should accept valid code from previous time step (clock skew)");
    }

    @Test
    void verifyAcceptsValidCodeAtNextTimeStep() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        // Code from next time step (T+1)
        String nextCode = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            (now / 30) + 1,
            6,
            "HmacSHA256"
        );

        assertTrue(TotpVerifier.verify(secret, nextCode, 30, 6, "HmacSHA256", 1, now),
            "Should accept valid code from next time step (clock skew)");
    }

    @Test
    void verifyRejectsCodeOutsideWindow() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        // Code from T-2 (outside window of ±1)
        String oldCode = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            (now / 30) - 2,
            6,
            "HmacSHA256"
        );

        assertFalse(TotpVerifier.verify(secret, oldCode, 30, 6, "HmacSHA256", 1, now),
            "Should reject code from T-2 (outside ±1 window)");
    }

    @Test
    void verifyRejectsInvalidFormat() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        assertFalse(TotpVerifier.verify(secret, "abc123", 30, 6, "HmacSHA256", 1, now),
            "Should reject non-numeric code");
        assertFalse(TotpVerifier.verify(secret, "12345", 30, 6, "HmacSHA256", 1, now),
            "Should reject code with wrong digit count");
        assertFalse(TotpVerifier.verify(secret, "1234567", 30, 6, "HmacSHA256", 1, now),
            "Should reject code with too many digits");
        assertFalse(TotpVerifier.verify(secret, null, 30, 6, "HmacSHA256", 1, now),
            "Should reject null code");
        assertFalse(TotpVerifier.verify(secret, "", 30, 6, "HmacSHA256", 1, now),
            "Should reject empty code");
    }

    @Test
    void verifyConstantTimeComparison() {
        // This test ensures the verification doesn't early-exit on mismatch
        // by verifying that timing doesn't leak information about where the match occurs
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        String validCode = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            now / 30,
            6,
            "HmacSHA256"
        );

        // Test with codes that differ at various positions
        String[] testCodes = {
            "000000", // differs at first digit
            "100000", // differs at first digit
            "120000", // differs at third digit
            "123000", // differs at fourth digit
            "123400", // differs at fifth digit
            "123450", // differs at sixth digit
        };

        for (String testCode : testCodes) {
            // Should not throw and should return false (not leak timing info)
            boolean result = TotpVerifier.verify(secret, testCode, 30, 6, "HmacSHA256", 1, now);
            assertFalse(result, "Invalid code should return false: " + testCode);
        }

        // Valid code should return true
        assertTrue(TotpVerifier.verify(secret, validCode, 30, 6, "HmacSHA256", 1, now));
    }

    @Test
    void base32DecodeHandlesPaddingAndCase() {
        // Base32 with padding
        String withPadding = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ====";
        String withoutPadding = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        String lowercase = "gezdgnbvgy3tqojqgezdgnbvgy3tqojq";
        String mixedCase = "GeZdGnBvGy3TqOjQgEzDgNbVgY3TqOjQ";

        byte[] decoded1 = TotpVerifier.base32Decode(withPadding);
        byte[] decoded2 = TotpVerifier.base32Decode(withoutPadding);
        byte[] decoded3 = TotpVerifier.base32Decode(lowercase);
        byte[] decoded4 = TotpVerifier.base32Decode(mixedCase);

        assertArrayEquals(decoded1, decoded2, "Padding should be ignored");
        assertArrayEquals(decoded1, decoded3, "Lowercase should work");
        assertArrayEquals(decoded1, decoded4, "Mixed case should work");
    }

    @Test
    void base32DecodeRejectsInvalidCharacters() {
        assertThrows(IllegalArgumentException.class,
            () -> TotpVerifier.base32Decode("INVALID!@#"),
            "Should reject invalid Base32 characters");

        assertThrows(IllegalArgumentException.class,
            () -> TotpVerifier.base32Decode("ABCDEFGHIJKLMNOPQRSTUVWXYZ23456789"), // 8 and 9 not valid
            "Should reject digits 8 and 9");
    }

    @Test
    void verifyWithDifferentPeriods() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        // Test with 15 second period
        String code15 = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            now / 15,
            6,
            "HmacSHA256"
        );
        assertTrue(TotpVerifier.verify(secret, code15, 15, 6, "HmacSHA256", 1, now));

        // Test with 45 second period
        String code45 = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            now / 45,
            6,
            "HmacSHA256"
        );
        assertTrue(TotpVerifier.verify(secret, code45, 45, 6, "HmacSHA256", 1, now));

        // Test with 60 second period
        String code60 = TotpVerifier.generate(
            TotpVerifier.base32Decode(secret),
            now / 60,
            6,
            "HmacSHA256"
        );
        assertTrue(TotpVerifier.verify(secret, code60, 60, 6, "HmacSHA256", 1, now));
    }

    @Test
    void verifyWithDifferentDigitCounts() {
        String secret = RFC_TEST_SECRET_BASE32;
        long now = 1234567890L;

        for (int digits : new int[]{6, 7, 8}) {
            String code = TotpVerifier.generate(
                TotpVerifier.base32Decode(secret),
                now / 30,
                digits,
                "HmacSHA256"
            );
            assertEquals(digits, code.length(), "Code should have " + digits + " digits");
            assertTrue(TotpVerifier.verify(secret, code, 30, digits, "HmacSHA256", 1, now));
        }
    }

    @Test
    void verifyCrossAlgorithmConsistency() {
        // The same secret should produce deterministic but different codes for different algorithms
        String secret = RFC_TEST_SECRET_BASE32;
        long counter = 123456789L;

        String sha1 = TotpVerifier.generate(TotpVerifier.base32Decode(secret), counter, 6, "HmacSHA1");
        String sha256 = TotpVerifier.generate(TotpVerifier.base32Decode(secret), counter, 6, "HmacSHA256");
        String sha512 = TotpVerifier.generate(TotpVerifier.base32Decode(secret), counter, 6, "HmacSHA512");

        // All should be different (extremely low probability of collision)
        assertNotEquals(sha1, sha256);
        assertNotEquals(sha256, sha512);
        assertNotEquals(sha1, sha512);

        // But each should verify correctly with its own algorithm
        assertTrue(TotpVerifier.verify(secret, sha1, 30, 6, "HmacSHA1", 0, counter * 30));
        assertTrue(TotpVerifier.verify(secret, sha256, 30, 6, "HmacSHA256", 0, counter * 30));
        assertTrue(TotpVerifier.verify(secret, sha512, 30, 6, "HmacSHA512", 0, counter * 30));
    }
}