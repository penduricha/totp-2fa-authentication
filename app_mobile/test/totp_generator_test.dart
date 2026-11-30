// Copyright (c) 2024. Licensed under MIT.
// RFC 6238 Test Vectors for TOTP Generator (Dart/Flutter)
//
// This test file validates the TotpGenerator implementation against the
// official test vectors defined in RFC 6238 Appendix B and RFC 4226 Appendix D.
//
// Reference:
// - RFC 6238: https://tools.ietf.org/html/rfc6238
// - RFC 4226: https://tools.ietf.org/html/rfc4226

import 'package:flutter_test/flutter_test.dart';
import 'package:my_flutter_app/features/authenticator/presentation/screens/totp_generator.dart';

void main() {
  group('TotpGenerator - RFC 6238 Test Vectors', () {
    // RFC 4226 / RFC 6238 standard test secret (20 bytes = "12345678901234567890" in ASCII)
    // Base32 encoded: GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ
    const String rfcTestSecretBase32 = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

    // RFC 6238 test times and expected values for HMAC-SHA1 (from RFC 6238 Appendix B)
    // Time step = 30 seconds, T0 = 0
    // RFC test vectors use 8 digits; our implementation defaults to 6 digits
    group('HMAC-SHA1 (RFC 6238 Appendix B)', () {
      // Test vectors from RFC 6238 Appendix B, Table 1
      // Time (Unix)     | T (counter) | 8-digit TOTP | Expected 6-digit (last 6 digits)
      final testCases = [
        // time, expected 8-digit, expected 6-digit
        (59, '94287082', '287082'),        // T = 1
        (1111111109, '07081804', '081804'), // T = 37037036
        (1111111111, '14050471', '050471'), // T = 37037037
        (1234567890, '89005924', '005924'), // T = 41152263
        (2000000000, '69279037', '279037'), // T = 66666666
        (20000000000, '65353130', '353130'), // T = 666666666
      ];

      for (final (time, expected8Digit, expected6Digit) in testCases) {
        test('generates correct 8-digit code at time $time', () {
          final code = TotpGenerator.generate(
            rfcTestSecretBase32,
            period: 30,
            digits: 8,
            algorithm: TotpAlgorithm.sha1,
            at: DateTime.fromMillisecondsSinceEpoch(time * 1000, isUtc: true),
          );
          expect(code, equals(expected8Digit),
              reason: 'RFC 6238 HMAC-SHA1 8-digit test vector failed at time $time');
        });

        test('generates correct 6-digit code at time $time', () {
          final code = TotpGenerator.generate(
            rfcTestSecretBase32,
            period: 30,
            digits: 6,
            algorithm: TotpAlgorithm.sha1,
            at: DateTime.fromMillisecondsSinceEpoch(time * 1000, isUtc: true),
          );
          expect(code, equals(expected6Digit),
              reason: 'RFC 6238 HMAC-SHA1 6-digit test vector failed at time $time');
        });
      }
    });

    group('HMAC-SHA256 (RFC 6238 Appendix B)', () {
      // RFC 6238 Appendix B test vectors for HMAC-SHA256
      // Secret: "12345678901234567890123456789012" (32 bytes)
      // Base32: GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA
      const String sha256Secret = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA';

      final testCases = [
        (59, '46119246'),
        (1111111109, '68084774'),
        (1111111111, '67062674'),
        (1234567890, '91819424'),
        (2000000000, '90698825'),
        (20000000000, '77737706'),  // Note: RFC has 77737706 (not 77731105)
      ];

      for (final (time, expected) in testCases) {
        test('generates correct 8-digit HMAC-SHA256 code at time $time', () {
          final code = TotpGenerator.generate(
            sha256Secret,
            period: 30,
            digits: 8,
            algorithm: TotpAlgorithm.sha256,
            at: DateTime.fromMillisecondsSinceEpoch(time * 1000, isUtc: true),
          );
          expect(code, equals(expected),
              reason: 'RFC 6238 HMAC-SHA256 test vector failed at time $time');
        });
      }
    });

    group('HMAC-SHA512 (RFC 6238 Appendix B)', () {
      // RFC 6238 Appendix B test vectors for HMAC-SHA512
      // Same secret as SHA256
      const String sha512Secret = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA';

      final testCases = [
        (59, '90693936'),
        (1111111109, '25091201'),
        (1111111111, '99943326'),
        (1234567890, '93441116'),
        (2000000000, '38618901'),
        (20000000000, '47863826'),
      ];

      for (final (time, expected) in testCases) {
        test('generates correct 8-digit HMAC-SHA512 code at time $time', () {
          final code = TotpGenerator.generate(
            sha512Secret,
            period: 30,
            digits: 8,
            algorithm: TotpAlgorithm.sha512,
            at: DateTime.fromMillisecondsSinceEpoch(time * 1000, isUtc: true),
          );
          expect(code, equals(expected),
              reason: 'RFC 6238 HMAC-SHA512 test vector failed at time $time');
        });
      }
    });
  });

  group('TotpGenerator - Core Functionality', () {
    const String testSecret = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';
    const int testTime = 1234567890;

    test('generates same code for same parameters', () {
      final code1 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );
      final code2 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );
      expect(code1, equals(code2));
    });

    test('generates different codes for different time steps', () {
      final code1 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );
      final code2 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch((testTime + 30) * 1000, isUtc: true),
      );
      expect(code1, isNot(equals(code2)));
    });

    test('generates different codes for different algorithms', () {
      final codeSha1 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha1,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );
      final codeSha256 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );
      final codeSha512 = TotpGenerator.generate(
        testSecret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha512,
        at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
      );

      expect(codeSha1, isNot(equals(codeSha256)));
      expect(codeSha256, isNot(equals(codeSha512)));
      expect(codeSha1, isNot(equals(codeSha512)));
    });

    test('generates codes with correct digit count', () {
      for (final digits in [6, 7, 8]) {
        final code = TotpGenerator.generate(
          testSecret,
          period: 30,
          digits: digits,
          algorithm: TotpAlgorithm.sha256,
          at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
        );
        expect(code.length, equals(digits),
            reason: 'Code should have $digits digits but has ${code.length}');
        // Verify it's all digits
        expect(code, matches(RegExp(r'^\d+$')));
      }
    });

    test('works with different periods', () {
      final periods = [15, 30, 45, 60];
      for (final period in periods) {
        final code = TotpGenerator.generate(
          testSecret,
          period: period,
          digits: 6,
          algorithm: TotpAlgorithm.sha256,
          at: DateTime.fromMillisecondsSinceEpoch(testTime * 1000, isUtc: true),
        );
        expect(code.length, equals(6));
      }
    });
  });

  group('TotpGenerator - Base32 Decoding', () {
    test('handles padding correctly', () {
      const withPadding = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ====';
      const withoutPadding = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

      final decoded1 = TotpGenerator._base32Decode(withPadding);
      final decoded2 = TotpGenerator._base32Decode(withoutPadding);

      expect(decoded1, equals(decoded2));
    });

    test('handles lowercase input', () {
      const lowercase = 'gezdgnbvgy3tqojqgezdgnbvgy3tqojq';
      const uppercase = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

      final decoded1 = TotpGenerator._base32Decode(lowercase);
      final decoded2 = TotpGenerator._base32Decode(uppercase);

      expect(decoded1, equals(decoded2));
    });

    test('handles mixed case input', () {
      const mixedCase = 'GeZdGnBvGy3TqOjQgEzDgNbVgY3TqOjQ';
      const uppercase = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

      final decoded1 = TotpGenerator._base32Decode(mixedCase);
      final decoded2 = TotpGenerator._base32Decode(uppercase);

      expect(decoded1, equals(decoded2));
    });

    test('handles whitespace and dashes', () {
      const withSpaces = 'GEZDGNBVGY3TQOJQ GEZDGNBVGY3TQOJQ';
      const withDashes = 'GEZDGNBVGY3TQOJQ-GEZDGNBVGY3TQOJQ';
      const clean = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

      final decoded1 = TotpGenerator._base32Decode(withSpaces);
      final decoded2 = TotpGenerator._base32Decode(withDashes);
      final decoded3 = TotpGenerator._base32Decode(clean);

      expect(decoded1, equals(decoded3));
      expect(decoded2, equals(decoded3));
    });

    test('throws on invalid characters', () {
      expect(
        () => TotpGenerator._base32Decode('INVALID!@#'),
        throwsFormatException,
      );
    });

    test('throws on digits 8 and 9', () {
      expect(
        () => TotpGenerator._base32Decode('ABCDEFGHIJKLMNOPQRSTUVWXYZ23456789'),
        throwsFormatException,
      );
    });
  });

  group('TotpAlgorithm - Parsing', () {
    test('parses standard algorithm names', () {
      expect(TotpAlgorithm.parse('HmacSHA1'), equals(TotpAlgorithm.sha1));
      expect(TotpAlgorithm.parse('HMAC-SHA1'), equals(TotpAlgorithm.sha1));
      expect(TotpAlgorithm.parse('SHA1'), equals(TotpAlgorithm.sha1));
      expect(TotpAlgorithm.parse('hmacsha1'), equals(TotpAlgorithm.sha1));

      expect(TotpAlgorithm.parse('HmacSHA256'), equals(TotpAlgorithm.sha256));
      expect(TotpAlgorithm.parse('HMAC-SHA256'), equals(TotpAlgorithm.sha256));
      expect(TotpAlgorithm.parse('SHA256'), equals(TotpAlgorithm.sha256));
      expect(TotpAlgorithm.parse('hmacsha256'), equals(TotpAlgorithm.sha256));

      expect(TotpAlgorithm.parse('HmacSHA512'), equals(TotpAlgorithm.sha512));
      expect(TotpAlgorithm.parse('HMAC-SHA512'), equals(TotpAlgorithm.sha512));
      expect(TotpAlgorithm.parse('SHA512'), equals(TotpAlgorithm.sha512));
      expect(TotpAlgorithm.parse('hmacsha512'), equals(TotpAlgorithm.sha512));
    });

    test('throws on unknown algorithm', () {
      expect(
        () => TotpAlgorithm.parse('HmacSHA384'),
        throwsFormatException,
      );
      expect(
        () => TotpAlgorithm.parse('MD5'),
        throwsFormatException,
      );
      expect(
        () => TotpAlgorithm.parse(''),
        throwsFormatException,
      );
      expect(
        () => TotpAlgorithm.parse(null),
        throwsFormatException,
      );
    });
  });

  group('TotpGenerator - Edge Cases', () {
    test('normalizes secret correctly', () {
      expect(TotpGenerator.normalizeSecret('abcd efgh-ijkl'), equals('ABCDEFGHIJKL'));
      expect(TotpGenerator.normalizeSecret('ABCD=EFGH'), equals('ABCDEFGH'));
      expect(TotpGenerator.normalizeSecret('  abc  def  '), equals('ABCDEF'));
    });

    test('uses default values when not specified', () {
      final code = TotpGenerator.generate(
        'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ',
        at: DateTime.fromMillisecondsSinceEpoch(1234567890 * 1000, isUtc: true),
      );
      expect(code.length, equals(6)); // default digits = 6
      // Can't easily test default period/algorithm without exposing internals,
      // but we verify the call doesn't throw
    });

    test('generates deterministic codes for fixed time', () {
      const secret = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';
      const time = 1234567890;

      // Generate multiple times with same fixed time
      final codes = List.generate(10, (_) => TotpGenerator.generate(
        secret,
        period: 30,
        digits: 6,
        algorithm: TotpAlgorithm.sha256,
        at: DateTime.fromMillisecondsSinceEpoch(time * 1000, isUtc: true),
      ));

      // All should be identical
      for (final code in codes) {
        expect(code, equals(codes.first));
      }
    });
  });
}