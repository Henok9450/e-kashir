import { Injectable, Logger } from '@nestjs/common';

export type TransactionDirection = 'INCOMING' | 'OUTGOING' | 'BALANCE_INQUIRY' | 'NON_FINANCIAL' | 'UNKNOWN';

export interface ParsedSmsResult {
  providerName: 'TELEBIRR' | 'CBE' | 'BOA' | 'AWASH' | 'UNKNOWN';
  providerTransactionRef: string | null;
  amountCents: number; // in ETB minor units (cents)
  currency: string;
  transactionTimestamp: Date; // Provider event time when detected, or SMS received time
  providerEventTime: Date | null;
  senderName: string | null;
  senderPhone: string | null;
  recipientPhone: string | null;
  recipientName: string | null;
  transactionType: 'RECEIVED' | 'SENT' | 'PAYMENT' | 'UNKNOWN';
  direction: TransactionDirection;
  isFinancial: boolean;
  isReversed: boolean;
  rawMessageText: string;
  confidenceScore: number; // 0 - 100
  parsingErrors: string[];
}

@Injectable()
export class SmsParserService {
  private readonly logger = new Logger(SmsParserService.name);

  /**
   * Parse financial SMS text (English & Amharic, Telebirr, CBE, BOA, Awash)
   */
  parse(rawText: string, receivedAt: Date = new Date()): ParsedSmsResult {
    const text = rawText.trim();
    const errors: string[] = [];

    // 1. Detect Direction & Financial nature
    const { direction, isFinancial, isReversed } = this.categorizeMessage(text);
    if (!isFinancial) {
      errors.push('Message is non-financial or does not represent a valid incoming payment receipt');
    }

    // 2. Detect Provider
    const provider = this.detectProvider(text);
    if (provider === 'UNKNOWN') {
      errors.push('Unknown or unsupported payment provider');
    }

    // 3. Extract Transaction Reference
    const ref = this.extractTransactionRef(text, provider);
    if (!ref) {
      errors.push('Transaction reference number not found or recognized');
    }

    // 4. Extract Amount (in ETB cents)
    const amountCents = this.extractAmountCents(text);
    if (amountCents <= 0) {
      errors.push('Transaction amount could not be parsed or is zero');
    }

    // 5. Extract Provider Event Timestamp vs Received Timestamp
    const providerEventTime = this.extractTimestamp(text);
    const timestamp = providerEventTime || receivedAt;

    // 6. Extract Sender / Recipient info
    const sender = this.extractSenderInfo(text);

    // 7. Calculate Confidence Score
    let confidence = 40;
    if (isFinancial) confidence += 20;
    if (provider !== 'UNKNOWN') confidence += 15;
    if (ref) confidence += 15;
    if (amountCents > 0) confidence += 10;
    if (direction === 'INCOMING') confidence = Math.min(confidence, 100);

    return {
      providerName: provider,
      providerTransactionRef: ref,
      amountCents,
      currency: 'ETB',
      transactionTimestamp: timestamp,
      providerEventTime,
      senderName: sender.name,
      senderPhone: sender.phone,
      recipientPhone: null,
      recipientName: null,
      transactionType: direction === 'INCOMING' ? 'RECEIVED' : direction === 'OUTGOING' ? 'SENT' : 'UNKNOWN',
      direction,
      isFinancial,
      isReversed,
      rawMessageText: text,
      confidenceScore: isFinancial ? Math.min(confidence, 100) : 0,
      parsingErrors: errors,
    };
  }

  private categorizeMessage(text: string): {
    direction: TransactionDirection;
    isFinancial: boolean;
    isReversed: boolean;
  } {
    const lower = text.toLowerCase();

    // Check reversal
    const isReversed = lower.includes('reversed') || lower.includes('reversal') || text.includes('ተመላሽ');

    // Check balance inquiry / notification
    if (
      (lower.includes('balance is') || lower.includes('current balance') || text.includes('ቀሪ ሂሳብ')) &&
      !lower.includes('received') &&
      !lower.includes('credited') &&
      !text.includes('ደርሶዎታል')
    ) {
      return { direction: 'BALANCE_INQUIRY', isFinancial: false, isReversed };
    }

    // Check non-financial promotional / OTP / system message
    if (
      lower.includes('otp') ||
      lower.includes('verification code') ||
      lower.includes('package renewal') ||
      lower.includes('welcome to') ||
      text.includes('የማረጋገጫ ኮድ')
    ) {
      return { direction: 'NON_FINANCIAL', isFinancial: false, isReversed };
    }

    // Check Incoming payment
    const incomingIndicators = [
      'received',
      'credited',
      'deposited',
      'transferred to your account',
      'has paid you',
      'ደርሶዎታል',
      'የገንዘብ ገቢ ደርሶታል',
      'ገቢ ሆኗል',
      'ተቀብለዋል',
    ];
    const isIncoming = incomingIndicators.some((ind) => lower.includes(ind) || text.includes(ind));

    // Check Outgoing payment
    const outgoingIndicators = [
      'you have transferred',
      'sent etb',
      'you transferred',
      'debited',
      'payment of',
      'you paid',
      'ልከዋል',
      'ወጪ ሆኗል',
      'ክፍያ ተፈጽሟል',
    ];
    const isOutgoing = outgoingIndicators.some((ind) => lower.includes(ind) || text.includes(ind));

    if (isIncoming && !isOutgoing) {
      return { direction: 'INCOMING', isFinancial: true, isReversed };
    }

    if (isOutgoing && !isIncoming) {
      return { direction: 'OUTGOING', isFinancial: true, isReversed };
    }

    // Fallback if financial keywords present
    if (lower.includes('telebirr') || lower.includes('cbe') || text.includes('ቴሌብር') || text.includes('ንግድ ባንክ')) {
      if (lower.includes('etb') || text.includes('ብር')) {
        // If it looks like a payment received format
        if (lower.includes('from') || text.includes('ከ')) {
          return { direction: 'INCOMING', isFinancial: true, isReversed };
        }
      }
    }

    return { direction: 'UNKNOWN', isFinancial: false, isReversed };
  }

  private detectProvider(text: string): 'TELEBIRR' | 'CBE' | 'BOA' | 'AWASH' | 'UNKNOWN' {
    const lower = text.toLowerCase();
    if (lower.includes('telebirr') || text.includes('ቴሌብር') || lower.includes('ethio telecom')) {
      return 'TELEBIRR';
    }
    if (lower.includes('cbe') || lower.includes('commercial bank') || text.includes('የኢትዮጵያ ንግድ ባንክ')) {
      return 'CBE';
    }
    if (lower.includes('abyssinia') || lower.includes('boa') || text.includes('አቢሲኒያ')) {
      return 'BOA';
    }
    if (lower.includes('awash') || text.includes('አዋሽ')) {
      return 'AWASH';
    }
    if (text.includes('የግብይት ቁጥር') || lower.includes('transaction number is')) {
      return 'TELEBIRR';
    }
    return 'UNKNOWN';
  }

  private extractTransactionRef(text: string, provider: string): string | null {
    const enPatterns = [
      /(?:transaction\s*(?:number|no|id)\s*(?:is|:)?\s*)([-_A-Za-z0-9]+)/i,
      /(?:trans\.?\s*id\s*:\s*)([-_A-Za-z0-9]+)/i,
      /(?:txn\s*id\s*:\s*)([-_A-Za-z0-9]+)/i,
      /(?:reference\s*(?:no|number|id)?\s*:\s*)([-_A-Za-z0-9]+)/i,
      /(?:ref\s*:\s*)([-_A-Za-z0-9]+)/i,
    ];

    for (const pattern of enPatterns) {
      const match = text.match(pattern);
      if (match && match[1]) {
        return match[1].trim();
      }
    }

    // Amharic Telebirr patterns:
    const amMatch = text.match(/የግብይት\s*ቁጥር\s*[:፡]?\s*([-_A-Za-z0-9]+)/);
    if (amMatch && amMatch[1]) {
      return amMatch[1].trim();
    }

    // Fallback: look for 8-14 alphanumeric code after keywords
    const fallbackMatch = text.match(/\b([A-Z0-9]{8,14})\b/);
    if (fallbackMatch && fallbackMatch[1]) {
      return fallbackMatch[1].trim();
    }

    return null;
  }

  private extractAmountCents(text: string): number {
    // 1. Prioritize amount explicitly associated with receiving transfer: "received ETB 5.00" or "ገቢ ETB 150.00"
    const receivedMatch = text.match(/(?:received|ገቢ|ተቀብለዋል|credited)\s+(?:ETB|Birr|ብር)?\s*([0-9,]+(?:\.[0-9]{1,2})?)/i);
    if (receivedMatch && receivedMatch[1]) {
      const cleaned = receivedMatch[1].replace(/,/g, '');
      const num = parseFloat(cleaned);
      if (!isNaN(num) && num > 0) {
        return Math.round(num * 100);
      }
    }

    // 2. English: "ETB 350.00" or "ETB350.00" or "350.00 ETB" or "ETB 1,250.50"
    const enMatch = text.match(/(?:ETB|Birr|ብር)\s*([0-9,]+(?:\.[0-9]{1,2})?)/i);
    if (enMatch && enMatch[1]) {
      const cleaned = enMatch[1].replace(/,/g, '');
      const num = parseFloat(cleaned);
      if (!isNaN(num)) {
        return Math.round(num * 100);
      }
    }

    // 3. Amharic: "350.00 ብር" or "350 ብር"
    const amMatch = text.match(/([0-9,]+(?:\.[0-9]{1,2})?)\s*(?:ብር|ETB)/i);
    if (amMatch && amMatch[1]) {
      const cleaned = amMatch[1].replace(/,/g, '');
      const num = parseFloat(cleaned);
      if (!isNaN(num)) {
        return Math.round(num * 100);
      }
    }

    // 4. Generic decimal extraction
    const genericMatch = text.match(/\b([0-9]{2,6}(?:\.[0-9]{2})?)\b/);
    if (genericMatch && genericMatch[1]) {
      const num = parseFloat(genericMatch[1]);
      if (!isNaN(num)) {
        return Math.round(num * 100);
      }
    }

    return 0;
  }

  private extractTimestamp(text: string): Date | null {
    // Pattern: DD/MM/YYYY HH:MM:SS or YYYY-MM-DD HH:MM:SS or DD-MM-YYYY HH:MM:SS
    const dateMatch = text.match(
      /(\d{1,4}[-/.]\d{1,2}[-/.]\d{2,4})\s+(\d{1,2}:\d{2}(?::\d{2})?)/,
    );

    if (dateMatch) {
      try {
        const rawDate = dateMatch[1];
        const rawTime = dateMatch[2];
        const parts = rawDate.split(/[-/.]/);
        let year: number, month: number, day: number;

        if (parts[0].length === 4) {
          // YYYY-MM-DD
          year = parseInt(parts[0], 10);
          month = parseInt(parts[1], 10) - 1;
          day = parseInt(parts[2], 10);
        } else {
          // DD/MM/YYYY
          day = parseInt(parts[0], 10);
          month = parseInt(parts[1], 10) - 1;
          year = parseInt(parts[2], 10);
          if (year < 100) year += 2000;
        }

        const timeParts = rawTime.split(':');
        const hour = parseInt(timeParts[0], 10);
        const min = parseInt(timeParts[1], 10);
        const sec = timeParts[2] ? parseInt(timeParts[2], 10) : 0;

        return new Date(Date.UTC(year, month, day, hour, min, sec));
      } catch (err) {
        this.logger.warn(`Failed parsing date from string: ${dateMatch[0]}`);
      }
    }

    return null;
  }

  private extractSenderInfo(text: string): { name: string | null; phone: string | null } {
    let name: string | null = null;
    let phone: string | null = null;

    // Supports names with masked phone numbers like: Belayneh Tena(2519****1233)  on 16/11/2026
    const enNamePhoneMatch = text.match(
      /(?:from|ከ)\s+([A-Za-z\u1200-\u137F\s]+?)(?:\s*\(([\d*+]{8,16})\))?\s+(?:on|በ|at)/i,
    );

    if (enNamePhoneMatch) {
      name = enNamePhoneMatch[1].trim();
      if (enNamePhoneMatch[2]) {
        phone = enNamePhoneMatch[2].trim();
      }
    }

    if (!phone) {
      const phoneMatch = text.match(/(?:09[\d*]{8}|2519[\d*]{8}|07[\d*]{8}|2517[\d*]{8})/);
      if (phoneMatch) {
        phone = phoneMatch[0];
      }
    }

    return { name, phone };
  }
}
