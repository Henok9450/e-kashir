import { BadRequestException } from '@nestjs/common';

/**
 * RideLedger Ethiopian Phone Number Utility
 *
 * Normalizes all Ethiopian phone variations into canonical E.164 format:
 * +2519XXXXXXXX or +2517XXXXXXXX
 *
 * Supported formats:
 * - 0911223344 -> +251911223344
 * - 0711223344 -> +251711223344
 * - +251911223344 -> +251911223344
 * - 251911223344 -> +251911223344
 * - 911223344 -> +251911223344
 * - +251 91 122 3344 -> +251911223344
 * - 09-11-22-33-44 -> +251911223344
 */
export class PhoneUtil {
  /**
   * Normalizes an Ethiopian phone number to canonical E.164 string (+251XXXXXXXXX)
   * Throws BadRequestException if number is invalid.
   */
  public static normalizeEthiopianPhone(input: string): string {
    if (!input || typeof input !== 'string') {
      throw new BadRequestException('Phone number is required');
    }

    // Strip all whitespaces, dashes, dots, brackets, parentheses
    let cleaned = input.replace(/[\s\-\.\(\)]/g, '').trim();

    // Check if starts with +
    const hasPlus = cleaned.startsWith('+');
    if (hasPlus) {
      cleaned = cleaned.substring(1);
    }

    // Now cleaned contains only digits
    if (!/^\d+$/.test(cleaned)) {
      throw new BadRequestException(
        'Invalid phone number: contains non-numeric characters',
      );
    }

    // Case 1: 09XXXXXXXX or 07XXXXXXXX (10 digits)
    if (cleaned.length === 10 && (cleaned.startsWith('09') || cleaned.startsWith('07'))) {
      cleaned = '251' + cleaned.substring(1);
    }
    // Case 2: 9XXXXXXXX or 7XXXXXXXX (9 digits)
    else if (cleaned.length === 9 && (cleaned.startsWith('9') || cleaned.startsWith('7'))) {
      cleaned = '251' + cleaned;
    }
    // Case 3: 2519XXXXXXXX or 2517XXXXXXXX (12 digits)
    else if (
      cleaned.length === 12 &&
      (cleaned.startsWith('2519') || cleaned.startsWith('2517'))
    ) {
      // Already starts with 251
    } else {
      throw new BadRequestException(
        'Invalid Ethiopian phone number. Must start with 09, 07, or +251 followed by 9 or 7 and 8 digits (e.g., 0911223344).',
      );
    }

    // Canonical E.164 format
    const e164 = '+' + cleaned;

    // Strict regex validation: +251 followed by 7 or 9, followed by exactly 8 digits
    if (!/^\+251[79]\d{8}$/.test(e164)) {
      throw new BadRequestException(
        'Invalid Ethiopian phone number format. Must match +251 9XXXXXXXX or +251 7XXXXXXXX.',
      );
    }

    return e164;
  }

  /**
   * Formats E.164 for localized human display: e.g. +251 91 122 3344 or 0911 22 33 44
   */
  public static formatDisplay(e164: string, useLocalPrefix = false): string {
    if (!e164 || e164.length !== 13) return e164;
    // e164: +251 91 122 3344
    if (useLocalPrefix) {
      const local = '0' + e164.substring(4);
      return `${local.substring(0, 4)} ${local.substring(4, 6)} ${local.substring(6, 8)} ${local.substring(8)}`;
    }
    return `${e164.substring(0, 4)} ${e164.substring(4, 6)} ${e164.substring(6, 9)} ${e164.substring(9)}`;
  }
}
