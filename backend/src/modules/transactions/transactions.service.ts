import {
  BadRequestException,
  ConflictException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { SmsParserService } from '../sms-parser/sms-parser.service';
import {
  AllocateTransactionDto,
  ConfirmReconciliationDto,
  ImportTransactionDto,
} from './dto/transaction.dto';
import * as crypto from 'crypto';

@Injectable()
export class TransactionsService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly smsParser: SmsParserService,
  ) {}

  private generateTransactionId(): string {
    return `TX-${crypto.randomBytes(6).toString('hex').toUpperCase()}`;
  }

  /**
   * Import financial SMS message
   * Parses message, checks duplicate idempotency, stores transaction and evidence
   */
  async importSms(driverId: string, dto: ImportTransactionDto) {
    const parsed = this.smsParser.parse(dto.messageText);

    // Duplicate Detection: Check if this providerTransactionRef already exists for this driver
    if (parsed.providerTransactionRef) {
      const existing = await this.prisma.transaction.findUnique({
        where: {
          driverId_providerTransactionRef: {
            driverId,
            providerTransactionRef: parsed.providerTransactionRef,
          },
        },
        include: { paymentAllocations: { include: { trip: true } } },
      });

      if (existing) {
        return {
          duplicateDetected: true,
          message: `Transaction ${parsed.providerTransactionRef} was already imported. Returning existing transaction.`,
          transaction: this.enrichTransaction(existing),
          parsedEvidence: parsed,
        };
      }
    }

    const txId = this.generateTransactionId();

    const transaction = await this.prisma.transaction.create({
      data: {
        id: txId,
        driverId,
        providerTransactionRef: parsed.providerTransactionRef,
        providerName: parsed.providerName,
        amountCents: parsed.amountCents,
        currency: parsed.currency,
        source: (dto.source as any) || 'SMS_SHARE',
        verificationStatus: parsed.parsingErrors.length === 0 ? 'PARSED' : 'UNVERIFIED',
        transactionTimestamp: parsed.transactionTimestamp,
        rawMessageText: dto.messageText,
        senderName: parsed.senderName,
        senderPhone: parsed.senderPhone,
        notes:
          parsed.parsingErrors.length > 0
            ? `Parser notes: ${parsed.parsingErrors.join('; ')}`
            : null,
      },
      include: { paymentAllocations: true },
    });

    // Immutable Audit Log
    await this.prisma.auditLog.create({
      data: {
        entityName: 'Transaction',
        entityId: transaction.id,
        action: 'CREATE',
        performedById: driverId,
        newState: JSON.stringify(transaction),
      },
    });

    return {
      duplicateDetected: false,
      message: 'Transaction successfully imported and parsed',
      transaction: this.enrichTransaction(transaction),
      parsedEvidence: parsed,
    };
  }

  async getTransactions(
    driverId: string,
    query: {
      providerName?: string;
      verificationStatus?: string;
      startDate?: string;
      endDate?: string;
      unallocatedOnly?: boolean;
    },
  ) {
    const where: any = { driverId };
    if (query.providerName) where.providerName = query.providerName;
    if (query.verificationStatus) where.verificationStatus = query.verificationStatus;
    if (query.startDate || query.endDate) {
      where.transactionTimestamp = {};
      if (query.startDate) where.transactionTimestamp.gte = new Date(query.startDate);
      if (query.endDate) where.transactionTimestamp.lte = new Date(query.endDate);
    }

    const transactions = await this.prisma.transaction.findMany({
      where,
      include: {
        paymentAllocations: {
          where: { status: 'CONFIRMED' },
          include: { trip: true },
        },
      },
      orderBy: { transactionTimestamp: 'desc' },
      take: 100,
    });

    const enriched = transactions.map((tx) => this.enrichTransaction(tx));

    if (query.unallocatedOnly) {
      return enriched.filter((t) => t.financialSummary.unallocatedCents > 0);
    }

    return enriched;
  }

  async getTransactionById(id: string, driverId: string) {
    const tx = await this.prisma.transaction.findUnique({
      where: { id },
      include: {
        paymentAllocations: {
          include: { trip: true },
        },
      },
    });

    if (!tx || tx.driverId !== driverId) {
      throw new NotFoundException(`Transaction ${id} not found`);
    }

    return this.enrichTransaction(tx);
  }

  /**
   * Allocate transaction across one or more trips (many-to-many relationship)
   * Hardened with PostgreSQL row-level FOR UPDATE locking to prevent concurrency race conditions.
   */
  async allocateTransaction(
    transactionId: string,
    driverId: string,
    dto: AllocateTransactionDto,
  ) {
    if (!dto.allocations || dto.allocations.length === 0) {
      throw new BadRequestException('At least one allocation must be provided');
    }

    // Check sum of requested allocations upfront
    const requestedTotal = dto.allocations.reduce(
      (sum, item) => sum + item.amountCents,
      0,
    );

    if (requestedTotal <= 0) {
      throw new BadRequestException('Total requested allocation must be greater than zero');
    }

    // Sort allocations deterministically by tripId to eliminate deadlock risk on concurrent multi-trip allocations
    const sortedAllocations = [...dto.allocations].sort((a, b) =>
      a.tripId.localeCompare(b.tripId),
    );

    // Process all locking, validation, allocation creation, and trip updates inside atomic transaction
    const results = await this.prisma.$transaction(async (tx) => {
      // 1. Acquire PostgreSQL row-level lock on the transaction row
      // Explicit table name 'transactions', quoted column names to match PostgreSQL schema
      const lockedRows = await tx.$queryRaw<
        Array<{ id: string; amountCents: number; driverId: string; verificationStatus: string }>
      >`
        SELECT id, "amountCents", "driverId", "verificationStatus"
        FROM transactions
        WHERE id = ${transactionId}
        FOR UPDATE;
      `;

      const transactionRecord = lockedRows[0];
      if (!transactionRecord || transactionRecord.driverId !== driverId) {
        throw new NotFoundException(`Transaction ${transactionId} not found`);
      }

      // 2. Query all existing confirmed allocations inside the active row lock
      const existingAllocations = await tx.paymentAllocation.findMany({
        where: {
          transactionId: transactionId,
          status: 'CONFIRMED',
        },
      });

      // 3. IDEMPOTENT RETRY CHECK (Rigorous 1-to-1 Multiset Matching):
      // If client retries the exact same allocation request (e.g. lost response),
      // verify that every requested allocation matches a distinct existing allocation exactly once.
      if (
        sortedAllocations.length > 0 &&
        sortedAllocations.length === existingAllocations.length
      ) {
        const unmatchedExisting = [...existingAllocations];
        let isExactBijection = true;

        for (const reqItem of sortedAllocations) {
          const matchIndex = unmatchedExisting.findIndex(
            (ex) =>
              ex.tripId === reqItem.tripId &&
              ex.allocatedCents === reqItem.amountCents &&
              ex.allocatedBy === driverId,
          );

          if (matchIndex === -1) {
            isExactBijection = false;
            break;
          }
          // Consume matched existing allocation so duplicate trip requests cannot match the same record twice
          unmatchedExisting.splice(matchIndex, 1);
        }

        if (isExactBijection && unmatchedExisting.length === 0) {
          // Idempotent success: return existing allocations without re-creating or re-decrementing
          return existingAllocations;
        }
      }

      const alreadyAllocated = existingAllocations.reduce(
        (sum, a) => sum + a.allocatedCents,
        0,
      );
      const availableCents = transactionRecord.amountCents - alreadyAllocated;

      // 4. Strict bounds check inside transaction lock
      if (requestedTotal > availableCents) {
        throw new BadRequestException(
          `Requested allocation (${requestedTotal} cents) exceeds unallocated transaction balance (${availableCents} cents)`,
        );
      }

      // 5. Process each allocation and update target trip
      const createdAllocations = [];

      for (const item of sortedAllocations) {
        // Acquire row lock on trip in deterministic order to prevent trip status race conditions
        const lockedTrips = await tx.$queryRaw<
          Array<{ id: string; driverId: string; agreedFareCents: number }>
        >`
          SELECT id, "driverId", "agreedFareCents"
          FROM trips
          WHERE id = ${item.tripId}
          FOR UPDATE;
        `;
        const trip = lockedTrips[0];

        if (!trip || trip.driverId !== driverId) {
          throw new NotFoundException(`Trip ${item.tripId} not found`);
        }

        const allocation = await tx.paymentAllocation.create({
          data: {
            tripId: item.tripId,
            transactionId,
            allocatedCents: item.amountCents,
            allocationType: 'DRIVER_CONFIRMED',
            status: 'CONFIRMED',
            allocatedBy: driverId,
            notes: item.notes,
          },
        });

        // Recalculate trip payment status accurately inside transaction lock
        const [tripCashAgg, tripAllocAgg] = await Promise.all([
          tx.cashCollection.aggregate({
            where: { tripId: trip.id },
            _sum: { amountCents: true },
          }),
          tx.paymentAllocation.aggregate({
            where: { tripId: trip.id, status: 'CONFIRMED' },
            _sum: { allocatedCents: true },
          }),
        ]);

        const totalReceived =
          (tripCashAgg._sum.amountCents || 0) +
          (tripAllocAgg._sum.allocatedCents || 0);

        let newStatus = 'PARTIALLY_PAID';
        if (totalReceived >= trip.agreedFareCents) {
          newStatus = totalReceived > trip.agreedFareCents ? 'OVERPAID' : 'PAID';
        }

        await tx.trip.update({
          where: { id: trip.id },
          data: { paymentStatus: newStatus as any },
        });

        // Audit Log
        await tx.auditLog.create({
          data: {
            entityName: 'PaymentAllocation',
            entityId: allocation.id,
            action: 'ALLOCATE',
            performedById: driverId,
            newState: JSON.stringify(allocation),
          },
        });

        createdAllocations.push(allocation);
      }

      // 5. Update transaction status
      const newTotalAllocated = alreadyAllocated + requestedTotal;
      const txStatus =
        newTotalAllocated >= transactionRecord.amountCents ? 'USER_CONFIRMED' : 'PARSED';

      await tx.transaction.update({
        where: { id: transactionId },
        data: { verificationStatus: txStatus as any },
      });

      return createdAllocations;
    });

    return {
      message: 'Transaction successfully allocated to trip(s)',
      allocations: results,
    };
  }

  /**
   * Helper to format transaction financial figures
   */
  public enrichTransaction(tx: any) {
    const confirmedAllocations = (tx.paymentAllocations || []).filter(
      (a: any) => a.status === 'CONFIRMED',
    );
    const allocatedCents = confirmedAllocations.reduce(
      (sum: number, a: any) => sum + a.allocatedCents,
      0,
    );
    const unallocatedCents = Math.max(0, tx.amountCents - allocatedCents);

    return {
      ...tx,
      financialSummary: {
        amountETB: (tx.amountCents / 100).toFixed(2),
        allocatedETB: (allocatedCents / 100).toFixed(2),
        unallocatedETB: (unallocatedCents / 100).toFixed(2),
        allocatedCents,
        unallocatedCents,
        isFullyAllocated: unallocatedCents === 0,
      },
    };
  }
}
