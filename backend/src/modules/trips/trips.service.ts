import {
  BadRequestException,
  Injectable,
  Logger,
  NotFoundException,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import {
  ActivateRouteTripDto,
  CloseTripDto,
  CompleteTripDto,
  CreateTripDto,
  IngestActiveTripSmsDto,
} from './dto/trip.dto';
import { SmsParserService } from '../sms-parser/sms-parser.service';
import * as crypto from 'crypto';

@Injectable()
export class TripsService {
  private readonly logger = new Logger(TripsService.name);

  constructor(
    private readonly prisma: PrismaService,
    private readonly smsParser: SmsParserService,
  ) {}

  /**
   * Generate a readable business Trip ID, e.g. TR-20261116-A1B2
   */
  private generateTripId(): string {
    const dateStr = new Date().toISOString().slice(0, 10).replace(/-/g, '');
    const rand = crypto.randomBytes(2).toString('hex').toUpperCase();
    return `TR-${dateStr}-${rand}`;
  }

  /**
   * Enforce the One-Active-Trip-Per-Driver Rule
   */
  async assertNoActiveTrip(driverId: string) {
    const active = await this.prisma.trip.findFirst({
      where: { driverId, status: 'IN_PROGRESS' },
      select: { id: true, routeName: true, pickupLocation: true, destinationLocation: true, startTime: true },
    });

    if (active) {
      throw new BadRequestException(
        'You already have an active trip. Please close the current trip before starting another journey.',
      );
    }
  }

  /**
   * Activate a shared taxi trip from a saved Route Preset
   */
  async activateRouteTrip(driverId: string, routeId: string, dto: ActivateRouteTripDto) {
    // 1. Enforce one-active-trip rule
    await this.assertNoActiveTrip(driverId);

    // 2. Fetch Route Preset
    const route = await this.prisma.routePreset.findFirst({
      where: { id: routeId, driverId },
    });

    if (!route) {
      throw new NotFoundException(`Route preset ${routeId} not found`);
    }

    const tripId = this.generateTripId();

    // 3. Find vehicle if not provided
    let vehicleId = dto.vehicleId;
    if (!vehicleId) {
      const v = await this.prisma.vehicle.findFirst({
        where: { ownerId: driverId, isActive: true },
      });
      if (v) vehicleId = v.id;
    }

    // 4. Create Trip using route preset snapshot
    const trip = await this.prisma.trip.create({
      data: {
        id: tripId,
        driver: { connect: { id: driverId } },
        vehicle: vehicleId ? { connect: { id: vehicleId } } : undefined,
        routePreset: { connect: { id: route.id } },
        routeName: route.name,
        routeStart: route.startLocation,
        routeDestination: route.destination,
        routeStops: route.intermediateStops,
        pickupLocation: route.startLocation,
        destinationLocation: route.destination,
        agreedFareCents: route.defaultFareCents || 0,
        expectedMethod: 'TELEBIRR',
        tripSource: 'SHARED_MINIBUS',
        status: 'IN_PROGRESS',
        paymentStatus: 'UNPAID',
        startTime: new Date(),
        telebirrCollectionCents: 0,
        telebirrTransactionCount: 0,
      },
      include: {
        routePreset: true,
        vehicle: true,
        cashCollections: true,
        paymentAllocations: { include: { transaction: true } },
      },
    });

    // 5. Update route preset stats
    await this.prisma.routePreset.update({
      where: { id: route.id },
      data: {
        tripsCount: { increment: 1 },
        lastUsedAt: new Date(),
      },
    });

    // 6. Start active monitoring session
    const session = await this.prisma.smsMonitoringSession.create({
      data: {
        tripId: trip.id,
        driverId,
        deviceId: dto.deviceId,
        status: 'ACTIVE',
        sessionStart: new Date(),
      },
    });

    // 7. Audit Log
    await this.prisma.auditLog.create({
      data: {
        entityName: 'Trip',
        entityId: trip.id,
        action: 'ACTIVATE_ROUTE_JOURNEY',
        performedById: driverId,
        newState: JSON.stringify({ tripId: trip.id, routeId: route.id, routeName: route.name }),
      },
    });

    return {
      message: `Journey activated for route: ${route.name}`,
      trip: this.enrichTrip(trip),
      session,
    };
  }

  /**
   * Get the current active trip for a driver
   */
  async getActiveTrip(driverId: string) {
    const trip = await this.prisma.trip.findFirst({
      where: { driverId, status: 'IN_PROGRESS' },
      include: {
        routePreset: true,
        vehicle: true,
        cashCollections: true,
        paymentAllocations: {
          include: { transaction: true },
          orderBy: { createdAt: 'desc' },
        },
        monitoringSessions: {
          where: { status: 'ACTIVE' },
          include: {
            candidates: {
              orderBy: { createdAt: 'desc' },
            },
          },
        },
      },
    });

    if (!trip) {
      return null;
    }

    const durationSeconds = Math.round((Date.now() - trip.startTime.getTime()) / 1000);
    return {
      ...this.enrichTrip(trip),
      liveDurationSeconds: durationSeconds,
      livePanel: await this.getLiveMonitoringPanel(trip.id, driverId),
    };
  }

  /**
   * Close an active trip journey and prepare for the next trip
   */
  async closeTrip(tripId: string, driverId: string, dto: CloseTripDto) {
    const trip = await this.prisma.trip.findUnique({
      where: { id: tripId },
      include: {
        cashCollections: true,
        paymentAllocations: { where: { status: 'CONFIRMED' } },
        monitoringSessions: { where: { status: 'ACTIVE' } },
      },
    });

    if (!trip) {
      throw new NotFoundException(`Trip ${tripId} not found`);
    }

    if (trip.driverId !== driverId) {
      throw new BadRequestException('Unauthorized to modify this trip');
    }

    const durationSeconds = Math.round((Date.now() - trip.startTime.getTime()) / 1000);
    const cashCents = dto.cashCollectedCents || 0;

    if (cashCents > 0) {
      await this.prisma.cashCollection.create({
        data: {
          tripId,
          amountCents: cashCents,
          notes: dto.notes || 'Trip completion cash collection',
        },
      });
    }

    // End active monitoring sessions
    await this.prisma.smsMonitoringSession.updateMany({
      where: { tripId, status: 'ACTIVE' },
      data: {
        status: 'COMPLETED',
        sessionEnd: new Date(),
      },
    });

    const finalizedTrip = await this.prisma.trip.update({
      where: { id: tripId },
      data: {
        status: 'COMPLETED',
        completionTime: new Date(),
        durationSeconds,
        paymentStatus: 'PAID',
        notes: dto.notes ? `${trip.notes || ''}\n${dto.notes}`.trim() : trip.notes,
      },
      include: {
        routePreset: true,
        cashCollections: true,
        paymentAllocations: { include: { transaction: true } },
      },
    });

    const totalTelebirrCents = finalizedTrip.telebirrCollectionCents;
    const totalTransactions = finalizedTrip.telebirrTransactionCount;
    const avgFareCents = totalTransactions > 0 ? Math.round(totalTelebirrCents / totalTransactions) : 0;

    return {
      message: 'Trip closed and reconciliation finalized',
      summary: {
        tripId: finalizedTrip.id,
        routeName: finalizedTrip.routeName || `${finalizedTrip.pickupLocation} → ${finalizedTrip.destinationLocation}`,
        startTime: finalizedTrip.startTime,
        completionTime: finalizedTrip.completionTime,
        durationMinutes: Math.round(durationSeconds / 60),
        durationFormatted: `${Math.floor(durationSeconds / 60)}m ${durationSeconds % 60}s`,
        telebirrCollectionETB: (totalTelebirrCents / 100).toFixed(2),
        telebirrCollectionCents: totalTelebirrCents,
        telebirrTransactionCount: totalTransactions,
        averageTransactionETB: (avgFareCents / 100).toFixed(2),
        cashCollectedETB: (cashCents / 100).toFixed(2),
        totalCollectedETB: ((totalTelebirrCents + cashCents) / 100).toFixed(2),
      },
      trip: this.enrichTrip(finalizedTrip),
    };
  }

  /**
   * Automatic Ingestion & Auto-Registration of Incoming Telebirr SMS
   */
  async ingestActiveTripSms(tripId: string, driverId: string, dto: IngestActiveTripSmsDto) {
    const trip = await this.prisma.trip.findUnique({
      where: { id: tripId },
      include: {
        cashCollections: true,
        paymentAllocations: { where: { status: 'CONFIRMED' } },
      },
    });

    if (!trip) {
      throw new NotFoundException(`Trip ${tripId} not found`);
    }

    const receivedTime = dto.smsReceivedTime ? new Date(dto.smsReceivedTime) : new Date();
    const parsed = this.smsParser.parse(dto.rawSmsText, receivedTime);

    // Handle incoming reversal notification during trip
    if (parsed.isReversed && parsed.providerTransactionRef) {
      return await this.prisma.$transaction(async (tx) => {
        const originalTx = await tx.transaction.findFirst({
          where: { driverId, providerTransactionRef: parsed.providerTransactionRef },
        });

        if (originalTx) {
          await tx.transaction.update({
            where: { id: originalTx.id },
            data: { isReversed: true },
          });

          const allocs = await tx.paymentAllocation.findMany({
            where: { transactionId: originalTx.id, status: 'CONFIRMED' },
          });

          for (const alloc of allocs) {
            await tx.paymentAllocation.update({
              where: { id: alloc.id },
              data: {
                status: 'REVERSED',
                notes: `Auto-reversed: payment reversed by incoming reversal SMS ref ${parsed.providerTransactionRef}`,
              },
            });

            await tx.trip.update({
              where: { id: alloc.tripId },
              data: {
                telebirrCollectionCents: { decrement: alloc.allocatedCents },
              },
            });
          }

          return {
            accepted: true,
            automaticallyRegistered: false,
            registrationStatus: 'REVERSED',
            isReversed: true,
            providerRef: parsed.providerTransactionRef,
            amountETB: (originalTx.amountCents / 100).toFixed(2),
            amountCents: originalTx.amountCents,
            targetTripId: allocs[0]?.tripId || tripId,
            message: `Payment ${parsed.providerTransactionRef} was reversed and trip collections updated.`,
          };
        }

        return {
          accepted: false,
          automaticallyRegistered: false,
          registrationStatus: 'REVERSAL_TARGET_NOT_FOUND',
          isReversed: true,
          providerRef: parsed.providerTransactionRef,
          amountETB: undefined,
          targetTripId: tripId,
          message: `Reversal notice received for ref ${parsed.providerTransactionRef}, but original transaction was not found.`,
        };
      });
    }

    // 1. Filter out Outgoing, Balance Inquiries, and Non-financial notifications
    if (!parsed.isFinancial || parsed.direction !== 'INCOMING' || parsed.amountCents <= 0) {
      return {
        accepted: false,
        automaticallyRegistered: false,
        registrationStatus: parsed.direction === 'OUTGOING'
          ? 'OUTGOING'
          : parsed.direction === 'BALANCE_INQUIRY'
          ? 'BALANCE_INQUIRY'
          : 'UNSUPPORTED',
        direction: parsed.direction,
        provider: parsed.providerName,
        message: `Message ignored: only eligible incoming payment notifications are registered as trip revenue (detected: ${parsed.direction}).`,
      };
    }

    // 2. Validate Provider Event Timestamp
    const eventTime = parsed.providerEventTime || receivedTime;
    const hasReliableTimestamp = parsed.providerEventTime !== null;

    // 3. Active Trip Monitoring Session
    let session = await this.prisma.smsMonitoringSession.findFirst({
      where: { tripId, driverId, status: 'ACTIVE' },
    });

    if (!session) {
      session = await this.prisma.smsMonitoringSession.create({
        data: {
          tripId,
          driverId,
          deviceId: dto.deviceId,
          sessionStart: trip.startTime || new Date(),
          status: trip.status === 'IN_PROGRESS' ? 'ACTIVE' : 'COMPLETED',
        },
      });
    }

    // 4. Duplicate Reference Check
    if (parsed.providerTransactionRef) {
      const existingTxn = await this.prisma.transaction.findFirst({
        where: {
          driverId,
          providerTransactionRef: parsed.providerTransactionRef,
        },
      });

      if (existingTxn) {
        // Record duplicate candidate without crediting twice
        const dupCandidate = await this.prisma.tripTransactionCandidate.create({
          data: {
            sessionId: session.id,
            tripId,
            transactionId: existingTxn.id,
            providerRef: parsed.providerTransactionRef,
            amountCents: parsed.amountCents,
            providerName: parsed.providerName,
            direction: 'INCOMING',
            providerEventTime: parsed.providerEventTime,
            smsReceivedTime: receivedTime,
            processedTime: new Date(),
            isWithinTripWindow: false,
            status: 'DUPLICATE',
            confidenceScore: 0,
            matchingReasons: `Duplicate transaction reference ${parsed.providerTransactionRef} already recorded`,
          },
        });

        return {
          accepted: false,
          automaticallyRegistered: false,
          registrationStatus: 'DUPLICATE',
          candidate: dupCandidate,
          message: `Transaction ${parsed.providerTransactionRef} already recorded. Duplicate ignored.`,
        };
      }
    }

    // 5. Unreliable / Missing Timestamp check
    if (!hasReliableTimestamp) {
      const unverifiedCandidate = await this.prisma.tripTransactionCandidate.create({
        data: {
          sessionId: session.id,
          tripId,
          providerRef: parsed.providerTransactionRef,
          amountCents: parsed.amountCents,
          providerName: parsed.providerName,
          direction: 'INCOMING',
          providerEventTime: null,
          smsReceivedTime: receivedTime,
          processedTime: new Date(),
          isWithinTripWindow: false,
          status: 'TIME_UNVERIFIED',
          confidenceScore: 50,
          matchingReasons: 'Missing reliable provider transaction event timestamp. Placed in review queue.',
        },
      });

      return {
        accepted: true,
        automaticallyRegistered: false,
        registrationStatus: 'TIME_UNVERIFIED',
        candidate: unverifiedCandidate,
        message: 'Transaction timestamp unverified. Placed in background review queue.',
      };
    }

    // 6. Window Eligibility Check
    const tripStart = trip.startTime ? trip.startTime.getTime() : Date.now();
    const windowStart = tripStart - 10 * 60 * 1000; // 10 min tolerance prior to start
    let windowEnd = Date.now() + 10 * 60 * 1000;
    if (trip.status === 'COMPLETED' && trip.completionTime) {
      windowEnd = trip.completionTime.getTime() + 30 * 60 * 1000; // 30 min grace for late-arriving SMS
    }

    const isWithinWindow = eventTime.getTime() >= windowStart && eventTime.getTime() <= windowEnd;

    // 7. Check if this is a late-arriving SMS that actually belongs to an earlier completed trip
    let targetTripId = tripId;
    if (!isWithinWindow && trip.status === 'IN_PROGRESS') {
      const earlierTrip = await this.prisma.trip.findFirst({
        where: {
          driverId,
          status: 'COMPLETED',
          startTime: { lte: eventTime },
          completionTime: { gte: new Date(eventTime.getTime() - 15 * 60 * 1000) },
        },
        orderBy: { completionTime: 'desc' },
      });

      if (earlierTrip) {
        targetTripId = earlierTrip.id;
        this.logger.log(`Late SMS associated with earlier completed trip ${earlierTrip.id} based on provider timestamp`);
      }
    }

    // 8. Execute in atomic transaction block: Transaction, Allocation, Candidate, and Trip Totals
    const { candidate } = await this.prisma.$transaction(async (tx) => {
      const transactionId = `TX-${crypto.randomBytes(4).toString('hex').toUpperCase()}`;
      const transactionRecord = await tx.transaction.create({
        data: {
          id: transactionId,
          driverId,
          providerName: parsed.providerName,
          providerTransactionRef: parsed.providerTransactionRef,
          amountCents: parsed.amountCents,
          currency: parsed.currency,
          transactionTimestamp: eventTime,
          providerEventTimestamp: parsed.providerEventTime,
          smsReceivedTimestamp: receivedTime,
          rawMessageText: parsed.rawMessageText,
          senderName: parsed.senderName,
          senderPhone: parsed.senderPhone,
          direction: 'INCOMING',
          verificationStatus: 'USER_CONFIRMED',
        },
      });

      // 9. AUTOMATIC REGISTRATION: Create Payment Allocation & Link to Trip
      // Validates that allocatedCents equals transaction amountCents exactly
      await tx.paymentAllocation.create({
        data: {
          tripId: targetTripId,
          transactionId: transactionRecord.id,
          allocatedCents: parsed.amountCents,
          allocationType: 'AUTOMATICALLY_REGISTERED',
          status: 'CONFIRMED',
          allocatedBy: driverId,
          isAutoRegistered: true,
          notes: `Automatic Telebirr passenger payment during trip ${targetTripId}`,
        },
      });

      // 10. Create Candidate Record with AUTOMATICALLY_REGISTERED status
      const candidateRecord = await tx.tripTransactionCandidate.create({
        data: {
          sessionId: session.id,
          tripId: targetTripId,
          transactionId: transactionRecord.id,
          providerRef: parsed.providerTransactionRef,
          amountCents: parsed.amountCents,
          providerName: parsed.providerName,
          direction: 'INCOMING',
          providerEventTime: parsed.providerEventTime,
          smsReceivedTime: receivedTime,
          processedTime: new Date(),
          isWithinTripWindow: true,
          status: 'AUTOMATICALLY_REGISTERED',
          isAutoRegistered: true,
          confidenceScore: parsed.confidenceScore,
          matchingReasons: 'Automatically captured and registered Telebirr passenger payment during active journey',
        },
      });

      // 11. Update Trip Totals
      await tx.trip.update({
        where: { id: targetTripId },
        data: {
          telebirrCollectionCents: { increment: parsed.amountCents },
          telebirrTransactionCount: { increment: 1 },
          lastPaymentCents: parsed.amountCents,
          lastPaymentAt: eventTime,
          paymentStatus: 'PAID',
        },
      });

      return { candidate: candidateRecord };
    });

    return {
      accepted: true,
      automaticallyRegistered: true,
      registrationStatus: 'AUTOMATICALLY_REGISTERED',
      amountETB: (parsed.amountCents / 100).toFixed(2),
      amountCents: parsed.amountCents,
      providerRef: parsed.providerTransactionRef,
      targetTripId,
      candidate,
      livePanel: await this.getLiveMonitoringPanel(targetTripId, driverId),
    };
  }

  /**
   * Get Live Active Trip Monitoring Panel
   */
  async getLiveMonitoringPanel(tripId: string, driverId: string) {
    const trip = await this.prisma.trip.findUnique({
      where: { id: tripId },
      include: {
        routePreset: true,
        cashCollections: true,
        paymentAllocations: {
          where: { status: 'CONFIRMED' },
          include: { transaction: true },
          orderBy: { createdAt: 'desc' },
        },
        monitoringSessions: {
          include: {
            candidates: {
              orderBy: { createdAt: 'desc' },
            },
          },
        },
      },
    });

    if (!trip) {
      throw new NotFoundException(`Trip ${tripId} not found`);
    }

    const allCandidates = trip.monitoringSessions.flatMap((s) => s.candidates);

    // Confirmed digital allocations
    const confirmedDigitalCents = trip.paymentAllocations.reduce((sum, a) => sum + a.allocatedCents, 0);
    const cashReceivedCents = trip.cashCollections.reduce((sum, c) => sum + c.amountCents, 0);
    const totalCollectedCents = confirmedDigitalCents + cashReceivedCents;

    const activeSession = trip.monitoringSessions.find((s) => s.status === 'ACTIVE') || trip.monitoringSessions[0] || null;
    const durationSeconds = Math.round((Date.now() - trip.startTime.getTime()) / 1000);

    return {
      tripId: trip.id,
      tripStatus: trip.status,
      routeName: trip.routeName || `${trip.pickupLocation} → ${trip.destinationLocation}`,
      pickupLocation: trip.pickupLocation,
      destinationLocation: trip.destinationLocation,
      routeStops: trip.routeStops,
      startTime: trip.startTime,
      durationSeconds,
      durationFormatted: `${Math.floor(durationSeconds / 60).toString().padStart(2, '0')}:${(durationSeconds % 60).toString().padStart(2, '0')}`,
      sessionStatus: activeSession ? activeSession.status : 'NO_SESSION',
      sessionId: activeSession ? activeSession.id : null,
      telebirrCollection: {
        totalCollectedETB: (trip.telebirrCollectionCents / 100).toFixed(2),
        totalCollectedCents: trip.telebirrCollectionCents,
        transactionCount: trip.telebirrTransactionCount,
        lastPaymentETB: trip.lastPaymentCents ? (trip.lastPaymentCents / 100).toFixed(2) : null,
        lastPaymentAt: trip.lastPaymentAt,
      },
      financialSummary: {
        totalCollectedETB: (totalCollectedCents / 100).toFixed(2),
        totalCollectedCents,
        confirmedDigitalETB: (confirmedDigitalCents / 100).toFixed(2),
        confirmedDigitalCents,
        cashReceivedETB: (cashReceivedCents / 100).toFixed(2),
        cashReceivedCents,
      },
      registeredPayments: trip.paymentAllocations.map((a) => ({
        id: a.id,
        amountETB: (a.allocatedCents / 100).toFixed(2),
        amountCents: a.allocatedCents,
        provider: a.transaction?.providerName || 'TELEBIRR',
        ref: a.transaction?.providerTransactionRef,
        payer: a.transaction?.senderName || 'Passenger',
        phone: a.transaction?.senderPhone,
        time: a.transaction?.transactionTimestamp,
        isAutoRegistered: a.isAutoRegistered,
      })),
      candidates: allCandidates,
    };
  }

  async createTrip(driverId: string, dto: CreateTripDto) {
    // If activating a trip as IN_PROGRESS, enforce one-active-trip rule
    if (dto.status === 'IN_PROGRESS') {
      await this.assertNoActiveTrip(driverId);
    }

    const tripId = this.generateTripId();
    const cashCents = dto.initialCashCollectedCents || 0;
    let paymentStatus = 'UNPAID';
    if (cashCents >= dto.agreedFareCents) {
      paymentStatus = cashCents > dto.agreedFareCents ? 'OVERPAID' : 'PAID';
    } else if (cashCents > 0) {
      paymentStatus = 'PARTIALLY_PAID';
    }

    const initialStatus = dto.status || (dto.initialCashCollectedCents ? 'COMPLETED' : 'IN_PROGRESS');

    const trip = await this.prisma.trip.create({
      data: {
        id: tripId,
        driver: { connect: { id: driverId } },
        vehicle: dto.vehicleId ? { connect: { id: dto.vehicleId } } : undefined,
        routePreset: dto.routePresetId ? { connect: { id: dto.routePresetId } } : undefined,
        pickupLocation: dto.pickupLocation,
        destinationLocation: dto.destinationLocation,
        agreedFareCents: dto.agreedFareCents,
        expectedMethod: (dto.expectedMethod as any) || 'CASH',
        tripSource: (dto.tripSource as any) || 'INDEPENDENT',
        passengerName: dto.passengerName,
        passengerPhone: dto.passengerPhone,
        notes: dto.notes,
        offlineLocalId: dto.offlineLocalId,
        status: initialStatus as any,
        paymentStatus: paymentStatus as any,
        startTime: new Date(),
        completionTime: initialStatus === 'COMPLETED' ? new Date() : null,
        cashCollections:
          cashCents > 0
            ? {
                create: {
                  amountCents: cashCents,
                  notes: 'Initial cash collection on trip creation',
                },
              }
            : undefined,
      },
      include: {
        cashCollections: true,
        paymentAllocations: { include: { transaction: true } },
      },
    });

    if (trip.status === 'IN_PROGRESS') {
      await this.prisma.smsMonitoringSession.create({
        data: {
          tripId: trip.id,
          driverId,
          status: 'ACTIVE',
          sessionStart: new Date(),
        },
      });
    }

    return this.enrichTrip(trip);
  }

  async activateTrip(tripId: string, driverId: string, deviceId?: string) {
    await this.assertNoActiveTrip(driverId);

    const trip = await this.prisma.trip.findUnique({
      where: { id: tripId },
      include: {
        cashCollections: true,
        paymentAllocations: { include: { transaction: true } },
      },
    });

    if (!trip) {
      throw new NotFoundException(`Trip ${tripId} not found`);
    }

    if (trip.driverId !== driverId) {
      throw new BadRequestException('Unauthorized to modify this trip');
    }

    const updatedTrip = await this.prisma.trip.update({
      where: { id: tripId },
      data: {
        status: 'IN_PROGRESS',
        startTime: trip.startTime || new Date(),
        completionTime: null,
      },
      include: {
        cashCollections: true,
        paymentAllocations: { include: { transaction: true } },
      },
    });

    let session = await this.prisma.smsMonitoringSession.findFirst({
      where: { tripId, driverId, status: 'ACTIVE' },
    });

    if (!session) {
      session = await this.prisma.smsMonitoringSession.create({
        data: {
          tripId,
          driverId,
          deviceId,
          sessionStart: new Date(),
          status: 'ACTIVE',
        },
      });
    }

    return {
      message: 'Trip activated and SMS monitoring session started',
      trip: this.enrichTrip(updatedTrip),
      session,
    };
  }

  async getTrips(
    driverId: string,
    query: {
      startDate?: string;
      endDate?: string;
      status?: string;
      paymentStatus?: string;
      fleetId?: string;
      limit?: number;
      offset?: number;
    },
  ) {
    const where: any = {};
    if (query.fleetId) {
      where.fleetId = query.fleetId;
    } else {
      where.driverId = driverId;
    }

    if (query.status) where.status = query.status;
    if (query.paymentStatus) where.paymentStatus = query.paymentStatus;

    if (query.startDate || query.endDate) {
      where.startTime = {};
      if (query.startDate) where.startTime.gte = new Date(query.startDate);
      if (query.endDate) where.startTime.lte = new Date(query.endDate);
    }

    const take = query.limit ? Number(query.limit) : 50;
    const skip = query.offset ? Number(query.offset) : 0;

    const [trips, total] = await Promise.all([
      this.prisma.trip.findMany({
        where,
        include: {
          routePreset: true,
          cashCollections: true,
          paymentAllocations: {
            where: { status: 'CONFIRMED' },
            include: { transaction: true },
          },
          vehicle: true,
        },
        orderBy: { startTime: 'desc' },
        take,
        skip,
      }),
      this.prisma.trip.count({ where }),
    ]);

    return {
      total,
      trips: trips.map((t) => this.enrichTrip(t)),
    };
  }

  async getTripById(tripId: string, userId: string) {
    const trip = await this.prisma.trip.findUnique({
      where: { id: tripId },
      include: {
        driver: { select: { id: true, fullName: true, phoneNumber: true } },
        vehicle: true,
        fleet: true,
        routePreset: true,
        cashCollections: true,
        paymentAllocations: {
          include: { transaction: true },
        },
        monitoringSessions: {
          include: { candidates: true },
        },
      },
    });

    if (!trip) {
      throw new NotFoundException(`Trip with ID ${tripId} not found`);
    }

    return this.enrichTrip(trip);
  }

  async completeTrip(tripId: string, driverId: string, dto: CompleteTripDto) {
    return this.closeTrip(tripId, driverId, {
      cashCollectedCents: dto.cashCollectedCents,
      notes: dto.notes,
    });
  }

  public enrichTrip(trip: any) {
    const confirmedAllocations = (trip.paymentAllocations || []).filter(
      (a: any) => a.status === 'CONFIRMED',
    );
    const digitalReceivedCents = confirmedAllocations.reduce(
      (sum: number, a: any) => sum + a.allocatedCents,
      0,
    );
    const cashReceivedCents = (trip.cashCollections || []).reduce(
      (sum: number, c: any) => sum + c.amountCents,
      0,
    );
    const totalReceivedCents = digitalReceivedCents + cashReceivedCents;
    const outstandingCents = Math.max(0, trip.agreedFareCents - totalReceivedCents);
    const overpaymentCents = Math.max(0, totalReceivedCents - trip.agreedFareCents);

    return {
      ...trip,
      financialSummary: {
        agreedFareETB: (trip.agreedFareCents / 100).toFixed(2),
        totalReceivedETB: (totalReceivedCents / 100).toFixed(2),
        cashReceivedETB: (cashReceivedCents / 100).toFixed(2),
        digitalReceivedETB: (digitalReceivedCents / 100).toFixed(2),
        telebirrCollectionETB: ((trip.telebirrCollectionCents || digitalReceivedCents) / 100).toFixed(2),
        outstandingETB: (outstandingCents / 100).toFixed(2),
        overpaymentETB: (overpaymentCents / 100).toFixed(2),
        totalReceivedCents,
        cashReceivedCents,
        digitalReceivedCents,
        telebirrCollectionCents: trip.telebirrCollectionCents || digitalReceivedCents,
        telebirrTransactionCount: trip.telebirrTransactionCount || confirmedAllocations.length,
        outstandingCents,
        overpaymentCents,
        isFullySettled: totalReceivedCents >= trip.agreedFareCents,
      },
    };
  }
}
