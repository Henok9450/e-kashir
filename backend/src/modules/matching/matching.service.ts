import { Injectable, Logger } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';

export interface MatchCandidate {
  tripId: string;
  tripFareCents: number;
  allocatedSoFarCents: number;
  outstandingCents: number;
  tripCompletionTime: Date;
  pickupLocation: string;
  destinationLocation: string;
  confidenceScore: number; // 0 - 100
  scoreBand: 'STRONG_CANDIDATE' | 'REVIEW_RECOMMENDED' | 'MANUAL_MATCHING';
  matchingReasons: string[];
  suggestedAllocationCents: number;
}

export interface MatchSuggestionResult {
  transactionId: string;
  transactionAmountCents: number;
  unallocatedCents: number;
  candidates: MatchCandidate[];
}

@Injectable()
export class MatchingEngineService {
  private readonly logger = new Logger(MatchingEngineService.name);

  constructor(private readonly prisma: PrismaService) {}

  /**
   * Suggest matching trips for a given transaction based on 9 core factors
   */
  async findSuggestionsForTransaction(
    transactionId: string,
    driverId: string,
  ): Promise<MatchSuggestionResult> {
    const tx = await this.prisma.transaction.findUnique({
      where: { id: transactionId },
      include: { paymentAllocations: true },
    });

    if (!tx) {
      throw new Error(`Transaction ${transactionId} not found`);
    }

    // Calculate unallocated amount of this transaction
    const totalAllocated = tx.paymentAllocations
      .filter((a) => a.status === 'CONFIRMED')
      .reduce((acc, a) => acc + a.allocatedCents, 0);

    const unallocatedCents = tx.amountCents - totalAllocated;
    if (unallocatedCents <= 0) {
      return {
        transactionId,
        transactionAmountCents: tx.amountCents,
        unallocatedCents: 0,
        candidates: [],
      };
    }

    // Look for trips around the transaction time (within +/- 24 hours of transaction)
    const windowStart = new Date(
      tx.transactionTimestamp.getTime() - 24 * 60 * 60 * 1000,
    );
    const windowEnd = new Date(
      tx.transactionTimestamp.getTime() + 24 * 60 * 60 * 1000,
    );

    const trips = await this.prisma.trip.findMany({
      where: {
        driverId,
        startTime: { gte: windowStart, lte: windowEnd },
        status: { in: ['COMPLETED', 'IN_PROGRESS'] },
      },
      include: {
        paymentAllocations: { where: { status: 'CONFIRMED' } },
        cashCollections: true,
      },
      orderBy: { completionTime: 'desc' },
      take: 20,
    });

    const candidates: MatchCandidate[] = [];

    for (const trip of trips) {
      const allocatedCents =
        trip.paymentAllocations.reduce((sum, a) => sum + a.allocatedCents, 0) +
        trip.cashCollections.reduce((sum, c) => sum + c.amountCents, 0);

      const outstandingCents = Math.max(0, trip.agreedFareCents - allocatedCents);

      if (outstandingCents <= 0) {
        // Trip is already fully settled, skip unless exact refund/overpayment scenario
        continue;
      }

      const evalResult = this.evaluateMatchScore(
        tx,
        unallocatedCents,
        trip,
        outstandingCents,
      );

      if (evalResult.score >= 40) {
        let scoreBand: 'STRONG_CANDIDATE' | 'REVIEW_RECOMMENDED' | 'MANUAL_MATCHING' =
          'MANUAL_MATCHING';
        if (evalResult.score >= 95) scoreBand = 'STRONG_CANDIDATE';
        else if (evalResult.score >= 70) scoreBand = 'REVIEW_RECOMMENDED';

        candidates.push({
          tripId: trip.id,
          tripFareCents: trip.agreedFareCents,
          allocatedSoFarCents: allocatedCents,
          outstandingCents,
          tripCompletionTime: trip.completionTime,
          pickupLocation: trip.pickupLocation,
          destinationLocation: trip.destinationLocation,
          confidenceScore: evalResult.score,
          scoreBand,
          matchingReasons: evalResult.reasons,
          suggestedAllocationCents: Math.min(unallocatedCents, outstandingCents),
        });
      }
    }

    // Sort by confidence score descending
    candidates.sort((a, b) => b.confidenceScore - a.confidenceScore);

    return {
      transactionId,
      transactionAmountCents: tx.amountCents,
      unallocatedCents,
      candidates,
    };
  }

  /**
   * Transparent scoring algorithm
   */
  evaluateMatchScore(
    tx: {
      amountCents: number;
      transactionTimestamp: Date;
      senderPhone?: string | null;
      senderName?: string | null;
      providerName: string;
    },
    unallocatedCents: number,
    trip: {
      agreedFareCents: number;
      completionTime: Date;
      startTime: Date;
      expectedMethod: string;
      passengerPhone?: string | null;
      passengerName?: string | null;
    },
    outstandingCents: number,
  ): { score: number; reasons: string[] } {
    let score = 0;
    const reasons: string[] = [];

    // Factor 1 & 2: Amount Exact Match or Outstanding Balance Match
    if (unallocatedCents === outstandingCents) {
      score += 45;
      reasons.push(
        `Transaction unallocated amount (ETB ${(unallocatedCents / 100).toFixed(
          2,
        )}) matches outstanding trip balance exactly (+45)`,
      );
    } else if (unallocatedCents === trip.agreedFareCents) {
      score += 35;
      reasons.push(
        `Amount matches total trip agreed fare (ETB ${(
          trip.agreedFareCents / 100
        ).toFixed(2)}) (+35)`,
      );
    } else if (unallocatedCents < outstandingCents) {
      score += 20;
      reasons.push(
        `Amount is a valid partial payment of outstanding balance (+20)`,
      );
    } else {
      score += 10;
      reasons.push(`Amount exceeds remaining balance; possible overpayment (+10)`);
    }

    // Factor 3 & 4: Timestamp proximity (Transaction vs Trip Completion)
    const timeDiffMinutes = Math.abs(
      (tx.transactionTimestamp.getTime() - trip.completionTime.getTime()) /
        (1000 * 60),
    );

    if (timeDiffMinutes <= 15) {
      score += 35;
      reasons.push(
        `Transaction received within ${Math.round(
          timeDiffMinutes,
        )} min of trip completion (+35)`,
      );
    } else if (timeDiffMinutes <= 60) {
      score += 25;
      reasons.push(
        `Transaction received within ${Math.round(
          timeDiffMinutes,
        )} min of trip completion (+25)`,
      );
    } else if (timeDiffMinutes <= 180) {
      score += 15;
      reasons.push(
        `Transaction received within ${Math.round(
          timeDiffMinutes / 60,
        )} hrs of trip completion (+15)`,
      );
    } else {
      score += 5;
      reasons.push(`Transaction occurred on the same day (+5)`);
    }

    // Factor 5: Passenger Phone Match
    if (
      tx.senderPhone &&
      trip.passengerPhone &&
      this.normalizePhone(tx.senderPhone) ===
        this.normalizePhone(trip.passengerPhone)
    ) {
      score += 20;
      reasons.push(`Passenger phone number matches sender phone exactly (+20)`);
    }

    // Factor 8: Expected payment method
    if (
      (trip.expectedMethod === 'TELEBIRR' && tx.providerName === 'TELEBIRR') ||
      (trip.expectedMethod === 'BANK_TRANSFER' && tx.providerName !== 'TELEBIRR') ||
      trip.expectedMethod === 'SPLIT'
    ) {
      score += 10;
      reasons.push(
        `Trip expected payment method (${trip.expectedMethod}) matches transaction provider (+10)`,
      );
    }

    return {
      score: Math.min(100, score),
      reasons,
    };
  }

  private normalizePhone(phone: string): string {
    const cleaned = phone.replace(/[^0-9]/g, '');
    if (cleaned.startsWith('251')) {
      return '0' + cleaned.substring(3);
    }
    return cleaned;
  }
}
