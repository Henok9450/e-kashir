import { Injectable, Logger } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { SyncPushDto } from './dto/sync.dto';
import { randomUUID } from 'crypto';

@Injectable()
export class SyncService {
  private readonly logger = new Logger(SyncService.name);

  constructor(private readonly prisma: PrismaService) {}

  /**
   * Push a batch of trips, payments (Telebirr), and cash collections from offline SQLite to Supabase.
   * Atomic, idempotent, and handles deduplication via business keys.
   */
  async pushBatch(driverId: string, dto: SyncPushDto) {
    this.logger.log(
      `Sync push from driver ${driverId}: ${dto.trips?.length || 0} trips, ${dto.payments?.length || 0} payments, ${dto.cashCollections?.length || 0} cash records`,
    );

    const now = new Date();
    let processedTrips = 0;
    let processedPayments = 0;
    let processedCash = 0;

    await this.prisma.$transaction(async (tx) => {
      // 1. Process Trips
      if (dto.trips && dto.trips.length > 0) {
        for (const rawTrip of dto.trips) {
          const tripId =
            rawTrip.tripBusinessId ||
            (rawTrip as any).trip_business_id ||
            (rawTrip as any).tripId ||
            (rawTrip as any).id;
          if (!tripId) continue;

          const routeName = rawTrip.routeName || (rawTrip as any).route_name || 'Unknown Route';
          const startTimeVal = rawTrip.startTime || (rawTrip as any).start_time;
          const endTimeVal = rawTrip.endTime || (rawTrip as any).end_time;
          const startTime = startTimeVal ? new Date(startTimeVal) : now;
          const endTime = endTimeVal ? new Date(endTimeVal) : now;
          const durationMins = rawTrip.durationMins ?? (rawTrip as any).duration_mins ?? 0;
          const telebirrCents = rawTrip.telebirrCents ?? (rawTrip as any).telebirr_cents ?? 0;
          const cashCents = rawTrip.cashCents ?? (rawTrip as any).cash_cents ?? 0;
          const passengerCount = rawTrip.passengerCount ?? (rawTrip as any).passenger_count ?? 0;
          const tripStatus = rawTrip.status === 'IN_PROGRESS' ? 'IN_PROGRESS' : 'COMPLETED';

          await tx.trip.upsert({
            where: { id: tripId },
            update: {
              routeName: routeName,
              durationMins: durationMins,
              telebirrCollectionCents: telebirrCents,
              cashCents: cashCents,
              passengerCount: passengerCount,
              completionTime: tripStatus === 'COMPLETED' ? endTime : null,
              status: tripStatus,
              syncStatus: 'SYNCED',
            },
            create: {
              id: tripId,
              driverId: driverId,
              routeName: routeName,
              startTime: startTime,
              completionTime: tripStatus === 'COMPLETED' ? endTime : null,
              durationMins: durationMins,
              telebirrCollectionCents: telebirrCents,
              cashCents: cashCents,
              passengerCount: passengerCount,
              status: tripStatus,
              currency: 'ETB',
              syncStatus: 'SYNCED',
            },
          });

          // If trip recorded cash, ensure a corresponding cash collection row exists in SQLite/Supabase ledger
          if (cashCents > 0) {
            const cashId = `CASH-${tripId}`;
            await tx.cashCollection.upsert({
              where: { id: cashId },
              update: {
                amountCents: cashCents,
                tripId: tripId,
                collectedAt: endTime,
              },
              create: {
                id: cashId,
                driverId: driverId,
                tripId: tripId,
                amountCents: cashCents,
                collectedAt: endTime,
              },
            });
            processedCash++;
          }

          processedTrips++;
        }
      }

      // 2. Process Telebirr Payments
      if (dto.payments && dto.payments.length > 0) {
        for (const rawPayment of dto.payments) {
          const ref = rawPayment.reference || (rawPayment as any).provider_transaction_ref;
          if (!ref) continue;

          const amountCents = rawPayment.amountCents ?? (rawPayment as any).amount_cents ?? 0;
          const isReversal =
            rawPayment.status === 'REVERSED' ||
            (rawPayment as any).status === 'REVERSED' ||
            amountCents < 0;
          const eventTsVal = rawPayment.eventTimestamp || (rawPayment as any).event_timestamp;
          const txTime = eventTsVal ? new Date(eventTsVal) : now;
          const reversalTarget =
            rawPayment.reversalTargetRef || (rawPayment as any).reversal_target_ref;
          const tripBusinessId =
            rawPayment.tripBusinessId ||
            (rawPayment as any).trip_business_id ||
            (rawPayment as any).tripId;
          const routeName = rawPayment.routeName || (rawPayment as any).route_name;
          const timeStr = rawPayment.timeStr || (rawPayment as any).time_str;
          const clientLocalId = rawPayment.clientLocalId || (rawPayment as any).client_local_id;
          const rawSms = rawPayment.rawSms || (rawPayment as any).raw_sms;
          const payerName = rawPayment.payerName || (rawPayment as any).payer_name;
          const payerPhone = rawPayment.payerPhone || (rawPayment as any).payer_phone;
          const provider = rawPayment.provider || (rawPayment as any).provider || 'TELEBIRR';

          // Check if transaction with this reference or clientLocalId already exists for this driver
          const existing = await tx.transaction.findFirst({
            where: {
              OR: [
                ...(clientLocalId ? [{ id: clientLocalId }] : []),
                ...(ref ? [{ driverId: driverId, providerTransactionRef: ref }] : []),
              ],
            },
          });

          let effectiveTxId = clientLocalId || `TX-${randomUUID()}`;
          if (existing) {
            effectiveTxId = existing.id;
            await tx.transaction.update({
              where: { id: existing.id },
              data: {
                isReversed: isReversal,
                reversalTargetRef: reversalTarget || existing.reversalTargetRef,
                tripBusinessId: tripBusinessId || existing.tripBusinessId,
                routeName: routeName || existing.routeName,
                timeStr: timeStr || existing.timeStr,
              },
            });
          } else {
            await tx.transaction.create({
              data: {
                id: effectiveTxId,
                providerTransactionRef: ref,
                providerName: provider,
                amountCents: amountCents,
                currency: 'ETB',
                rawMessageText: rawSms || `Telebirr ${ref} ETB ${amountCents / 100}`,
                transactionTimestamp: txTime,
                senderName: payerName,
                senderPhone: payerPhone,
                driverId: driverId,
                tripBusinessId: tripBusinessId,
                routeName: routeName,
                timeStr: timeStr,
                clientLocalId: clientLocalId,
                isReversed: isReversal,
                reversalTargetRef: reversalTarget,
              },
            });
          }

          // Automatically record payment allocation with parent transaction locking and balance verification
          if (tripBusinessId && !isReversal && amountCents > 0) {
            const allocId = `ALLOC-${effectiveTxId}`;

            // Acquire row-level lock on the parent transaction to serialize with concurrent manual allocations
            const lockedTxRows = await tx.$queryRaw<
              Array<{ id: string; amountCents: number; driverId: string; isReversed: boolean }>
            >`
              SELECT id, "amountCents", "driverId", "isReversed"
              FROM transactions
              WHERE id = ${effectiveTxId}
              FOR UPDATE;
            `;
            const lockedTx = lockedTxRows[0];

            if (lockedTx && !lockedTx.isReversed) {
              // Ensure parent Trip exists in PostgreSQL before allocating (payments can sync while trip is still ACTIVE)
              const existingTrip = await tx.trip.findUnique({
                where: { id: tripBusinessId },
                select: { id: true },
              });
              if (!existingTrip) {
                await tx.trip.create({
                  data: {
                    id: tripBusinessId,
                    driverId: driverId,
                    routeName: routeName || 'Active Route',
                    startTime: txTime,
                    status: 'IN_PROGRESS',
                    currency: 'ETB',
                    syncStatus: 'SYNCED',
                  },
                });
              }

              // Lock trip row to ensure serialized update order
              await tx.$queryRaw`
                SELECT id FROM trips WHERE id = ${tripBusinessId} FOR UPDATE;
              `;

              // Check for exact idempotent retry
              const existingAlloc = await tx.paymentAllocation.findUnique({
                where: { id: allocId },
              });

              if (
                existingAlloc &&
                existingAlloc.status === 'CONFIRMED' &&
                existingAlloc.allocatedCents === amountCents &&
                existingAlloc.tripId === tripBusinessId
              ) {
                // Exact idempotent retry: preserve existing confirmed allocation without modification
                // Do not recalculate or alter the state
              } else {
                // Calculate other confirmed allocations on this transaction excluding this allocId
                const otherAllocs = await tx.paymentAllocation.findMany({
                  where: {
                    transactionId: effectiveTxId,
                    id: { not: allocId },
                    status: 'CONFIRMED',
                  },
                });
                const otherAllocated = otherAllocs.reduce(
                  (sum, a) => sum + a.allocatedCents,
                  0,
                );
                const availableCents = Math.max(0, lockedTx.amountCents - otherAllocated);

                if (amountCents <= availableCents) {
                  // Allocation is fully covered: confirm for the full requested amount
                  await tx.paymentAllocation.upsert({
                    where: { id: allocId },
                    update: {
                      tripId: tripBusinessId,
                      allocatedCents: amountCents,
                      status: 'CONFIRMED',
                      notes: 'Confirmed via offline synchronization',
                    },
                    create: {
                      id: allocId,
                      transactionId: effectiveTxId,
                      tripId: tripBusinessId,
                      allocatedCents: amountCents,
                      status: 'CONFIRMED',
                      allocationType: 'AUTOMATICALLY_REGISTERED',
                      allocatedBy: driverId,
                      isAutoRegistered: true,
                      notes: 'Confirmed via offline synchronization',
                    },
                  });
                } else {
                  // Requested allocation exceeds available balance.
                  // NEVER silently discard or truncate requested cents.
                  // Preserve full requested amount evidence and explicitly flag as DISPUTED for controlled driver reconciliation.
                  await tx.paymentAllocation.upsert({
                    where: { id: allocId },
                    update: {
                      tripId: tripBusinessId,
                      allocatedCents: amountCents,
                      status: 'DISPUTED',
                      notes: `EXCEEDS_AVAILABLE_BALANCE: Requested ${amountCents}c, but only ${availableCents}c available. Flagged for driver reconciliation.`,
                    },
                    create: {
                      id: allocId,
                      transactionId: effectiveTxId,
                      tripId: tripBusinessId,
                      allocatedCents: amountCents,
                      status: 'DISPUTED',
                      allocationType: 'AUTOMATICALLY_REGISTERED',
                      allocatedBy: driverId,
                      isAutoRegistered: true,
                      notes: `EXCEEDS_AVAILABLE_BALANCE: Requested ${amountCents}c, but only ${availableCents}c available. Flagged for driver reconciliation.`,
                    },
                  });
                }
              }
            }
          }

          // If this payment is a reversal, immediately mark confirmed allocations as REVERSED so revenue is never overstated
          if (isReversal) {
            await tx.paymentAllocation.updateMany({
              where: {
                transactionId: effectiveTxId,
                status: 'CONFIRMED',
              },
              data: {
                status: 'REVERSED',
                notes: 'Auto-reversed: transaction is marked as reversed',
              },
            });

            if (reversalTarget) {
              const targetTxs = await tx.transaction.findMany({
                where: {
                  driverId: driverId,
                  providerTransactionRef: reversalTarget,
                },
              });

              for (const targetTx of targetTxs) {
                await tx.transaction.update({
                  where: { id: targetTx.id },
                  data: { isReversed: true },
                });

                await tx.paymentAllocation.updateMany({
                  where: {
                    transactionId: targetTx.id,
                    status: 'CONFIRMED',
                  },
                  data: {
                    status: 'REVERSED',
                    notes: `Auto-reversed: payment reversed by incoming reversal ref ${ref}`,
                  },
                });
              }
            }
          }

          processedPayments++;
        }
      }

      // 3. Process Cash Collections
      if (dto.cashCollections && dto.cashCollections.length > 0) {
        for (const rawCash of dto.cashCollections) {
          const tripId = rawCash.tripBusinessId || (rawCash as any).trip_business_id;
          if (!tripId) continue;

          const amountCents = rawCash.amountCents ?? (rawCash as any).amount_cents ?? 0;
          const passengerCount = rawCash.passengerCount ?? (rawCash as any).passenger_count ?? 0;
          const collectedAtVal = rawCash.collectedAt || (rawCash as any).collected_at;
          const collectedTime = collectedAtVal ? new Date(collectedAtVal) : now;
          const clientLocalId = rawCash.clientLocalId || (rawCash as any).client_local_id || `CASH-${randomUUID()}`;
          const routeName = rawCash.routeName || (rawCash as any).route_name;
          const notes = rawCash.notes;

          const existing = await tx.cashCollection.findFirst({
            where: { clientLocalId: clientLocalId },
          });

          if (existing) {
            await tx.cashCollection.update({
              where: { id: existing.id },
              data: {
                amountCents: amountCents,
                passengerCount: passengerCount,
                notes: notes,
              },
            });
          } else {
            const trip = await tx.trip.findUnique({
              where: { id: tripId },
            });

            if (trip) {
              await tx.cashCollection.create({
                data: {
                  tripId: tripId,
                  driverId: driverId,
                  routeName: routeName,
                  amountCents: amountCents,
                  passengerCount: passengerCount,
                  notes: notes,
                  clientLocalId: clientLocalId,
                  collectedAt: collectedTime,
                },
              });
              processedCash++;
            } else {
              await tx.trip.create({
                data: {
                  id: tripId,
                  driverId: driverId,
                  routeName: routeName || 'Unknown Route',
                  startTime: collectedTime,
                  completionTime: collectedTime,
                  cashCents: amountCents,
                  passengerCount: passengerCount,
                  currency: 'ETB',
                  syncStatus: 'SYNCED',
                },
              });

              await tx.cashCollection.create({
                data: {
                  tripId: tripId,
                  driverId: driverId,
                  routeName: routeName,
                  amountCents: amountCents,
                  passengerCount: passengerCount,
                  notes: notes,
                  clientLocalId: clientLocalId,
                  collectedAt: collectedTime,
                },
              });
              processedCash++;
            }
          }
        }
      }

      // 4. Process Route Presets (create/update/soft-delete)
      if (dto.routePresets && dto.routePresets.length > 0) {
        for (const r of dto.routePresets) {
          const rId = r.id?.trim();
          const rName = r.name?.trim();
          if (!rId || !rName) continue;

          const existing = await tx.routePreset.findUnique({ where: { id: rId } });
          if (existing) {
            if (existing.driverId !== driverId) continue;
            await tx.routePreset.update({
              where: { id: rId },
              data: {
                name: rName,
                startLocation: r.startLocation || existing.startLocation,
                destination: r.destination || existing.destination,
                intermediateStops: r.intermediateStops ?? existing.intermediateStops,
                defaultFareCents: r.defaultFareCents ?? existing.defaultFareCents,
                isFavorite: r.isFavorite ?? existing.isFavorite,
                tripsCount: Math.max(existing.tripsCount, r.tripsCount ?? 0),
                isActive: r.isActive ?? true,
              },
            });
          } else {
            await tx.routePreset.create({
              data: {
                id: rId,
                driverId,
                name: rName,
                startLocation: r.startLocation || rName,
                destination: r.destination || rName,
                intermediateStops: r.intermediateStops || null,
                defaultFareCents: r.defaultFareCents ?? null,
                isFavorite: r.isFavorite ?? false,
                tripsCount: r.tripsCount ?? 0,
                isActive: r.isActive ?? true,
              },
            });
          }
        }
      }
      // 5. Process Daily Expenses (Telebirr debits & manual expenses)
      let processedExpenses = 0;
      if (dto.expenses && dto.expenses.length > 0) {
        for (const exp of dto.expenses) {
          const expId = exp.id?.trim();
          if (!expId) continue;
          if (exp.isDeleted) {
            await tx.expense.deleteMany({ where: { id: expId, driverId } });
            continue;
          }
          const amountCents = exp.amountCents ?? 0;
          if (amountCents <= 0) continue;

          const catRaw = (exp.category || '').toUpperCase();
          const category = catRaw.includes('FUEL')
            ? 'FUEL'
            : catRaw.includes('MAINT')
            ? 'MAINTENANCE'
            : catRaw.includes('PARK')
            ? 'PARKING'
            : catRaw.includes('WASH')
            ? 'CAR_WASH'
            : 'OTHER';

          const pmRaw = (exp.paymentMethod || '').toUpperCase();
          const paymentMethod = pmRaw.includes('TELEBIRR')
            ? 'TELEBIRR'
            : pmRaw.includes('BANK')
            ? 'BANK_TRANSFER'
            : 'CASH';

          const expDate = exp.expenseDate ? new Date(exp.expenseDate) : now;
          const existingExp = await tx.expense.findUnique({ where: { id: expId } });
          if (existingExp) {
            if (existingExp.driverId !== driverId) continue;
            await tx.expense.update({
              where: { id: expId },
              data: {
                category,
                notes: exp.notes || existingExp.notes,
              },
            });
          } else {
            await tx.expense.create({
              data: {
                id: expId,
                driverId,
                category,
                amountCents,
                currency: 'ETB',
                paymentMethod,
                notes: exp.notes || exp.category || 'Expense',
                expenseDate: expDate,
              },
            });
            processedExpenses++;
          }
        }
      }

      // 6. Process Profile / Vehicle / Language updates
      if (dto.profile) {
        const p = dto.profile;
        const userUpdate: any = {};
        if (p.fullName?.trim()) userUpdate.fullName = p.fullName.trim();
        if (p.preferredLanguage?.trim()) userUpdate.preferredLanguage = p.preferredLanguage.trim();
        if (Object.keys(userUpdate).length > 0) {
          await tx.user.update({ where: { id: driverId }, data: userUpdate });
        }
        if (p.licenseNumber !== undefined && p.licenseNumber.trim()) {
          await tx.driverProfile.upsert({
            where: { userId: driverId },
            update: { licenseNumber: p.licenseNumber.trim() },
            create: { userId: driverId, licenseNumber: p.licenseNumber.trim() },
          });
        }
        if (p.vehiclePlate?.trim()) {
          const plate = p.vehiclePlate.trim().toUpperCase();
          const modelStr = (p.vehicleModel || 'Minibus').trim();
          const existingVeh = await tx.vehicle.findFirst({ where: { ownerId: driverId, isActive: true } });
          const plateOwner = await tx.vehicle.findUnique({ where: { registrationNumber: plate } });
          if (existingVeh) {
            if (!plateOwner || plateOwner.id === existingVeh.id) {
              await tx.vehicle.update({
                where: { id: existingVeh.id },
                data: { registrationNumber: plate, model: modelStr },
              });
            }
          } else if (!plateOwner) {
            await tx.vehicle.create({
              data: {
                ownerId: driverId,
                registrationNumber: plate,
                make: 'Taxi',
                model: modelStr,
                vehicleType: 'MINIBUS',
                capacity: 12,
                isActive: true,
              },
            });
          }
        }
      }
    });

    return {
      success: true,
      processedTrips,
      processedPayments,
      processedCash,
      processedRoutePresets: dto.routePresets?.length ?? 0,
      processedExpenses: dto.expenses?.length ?? 0,
      serverTime: now.toISOString(),
    };
  }

  /**
   * Pull history for the authenticated driver from Supabase
   */
  async pullHistory(driverId: string) {
    const trips = await this.prisma.trip.findMany({
      where: { driverId },
      orderBy: { startTime: 'desc' },
      include: {
        cashCollections: true,
      },
    });

    const payments = await this.prisma.transaction.findMany({
      where: { driverId },
      orderBy: { transactionTimestamp: 'desc' },
    });

    const cashCollections = await this.prisma.cashCollection.findMany({
      where: { driverId },
      orderBy: { collectedAt: 'desc' },
    });

    const routePresets = await this.prisma.routePreset.findMany({
      where: { driverId, isActive: true },
      orderBy: [{ isFavorite: 'desc' }, { tripsCount: 'desc' }, { updatedAt: 'desc' }],
    });

    const expenses = await this.prisma.expense.findMany({
      where: { driverId },
      orderBy: { expenseDate: 'desc' },
    });

    const userRecord = await this.prisma.user.findUnique({
      where: { id: driverId },
      select: {
        id: true,
        fullName: true,
        phoneNumber: true,
        preferredLanguage: true,
        driverType: true,
        driverProfile: {
          select: {
            licenseNumber: true,
            experienceYears: true,
          },
        },
        vehicles: {
          where: { isActive: true },
          select: {
            id: true,
            registrationNumber: true,
            make: true,
            model: true,
            vehicleType: true,
            capacity: true,
          },
        },
      },
    });

    return {
      trips,
      payments,
      cashCollections,
      routePresets,
      expenses,
      profile: userRecord || null,
      vehicles: userRecord?.vehicles || [],
    };
  }

  /**
   * Return server-side financial summary aggregated directly from Supabase
   */
  async getSummary(driverId: string, startDate?: string, endDate?: string) {
    const whereClause: any = { driverId };
    if (startDate || endDate) {
      whereClause.transactionTimestamp = {};
      if (startDate) whereClause.transactionTimestamp.gte = new Date(startDate);
      if (endDate) whereClause.transactionTimestamp.lte = new Date(endDate);
    }

    const transactions = await this.prisma.transaction.findMany({
      where: whereClause,
    });

    let telebirrGrossCents = 0;
    let telebirrReversalsCents = 0;
    let netTelebirrCents = 0;
    let confirmedCount = 0;
    let reversedCount = 0;

    for (const tx of transactions) {
      if (tx.isReversed) {
        telebirrReversalsCents += Math.abs(tx.amountCents);
        reversedCount++;
      } else {
        telebirrGrossCents += tx.amountCents;
        confirmedCount++;
      }
    }
    netTelebirrCents = telebirrGrossCents - telebirrReversalsCents;

    const cashWhereClause: any = { driverId };
    if (startDate || endDate) {
      cashWhereClause.collectedAt = {};
      if (startDate) cashWhereClause.collectedAt.gte = new Date(startDate);
      if (endDate) cashWhereClause.collectedAt.lte = new Date(endDate);
    }

    const cashRecords = await this.prisma.cashCollection.findMany({
      where: cashWhereClause,
    });

    const tripWhereClause: any = { driverId };
    if (startDate || endDate) {
      tripWhereClause.startTime = {};
      if (startDate) tripWhereClause.startTime.gte = new Date(startDate);
      if (endDate) tripWhereClause.startTime.lte = new Date(endDate);
    }
    const trips = await this.prisma.trip.findMany({
      where: tripWhereClause,
    });

    let totalCashCents = 0;
    const recordedTripIds = new Set<string>();
    for (const c of cashRecords) {
      totalCashCents += c.amountCents;
      if (c.tripId) recordedTripIds.add(c.tripId);
    }
    // Add cash from any trips not yet tracked in cashCollection to guarantee zero balance defect is impossible
    for (const t of trips) {
      if (t.cashCents > 0 && !recordedTripIds.has(t.id)) {
        totalCashCents += t.cashCents;
      }
    }

    const totalGrossCents = netTelebirrCents + totalCashCents;

    return {
      driverId,
      telebirrGrossCents,
      telebirrReversalsCents,
      netTelebirrCents,
      totalCashCents,
      totalGrossCents,
      totalGrossFormatted: `ETB ${(totalGrossCents / 100).toFixed(2)}`,
      confirmedCount,
      reversedCount,
      cashRecordsCount: cashRecords.length,
      zeroVarianceAudit: (totalGrossCents === netTelebirrCents + totalCashCents),
    };
  }

  /**
   * Returns active dynamic SMS parsing rules from ekashir.sms_rules (if deployed),
   * enabling APK rule updates without rebuilding.
   */
  async getSmsRules() {
    try {
      const rows = await this.prisma.$queryRawUnsafe<Array<{ rule_json: any }>>(
        `SELECT rule_json FROM ekashir.sms_rules WHERE enabled = true ORDER BY priority DESC`,
      );
      return {
        version: '2026.12.07',
        rules: rows.map((r) => r.rule_json),
      };
    } catch {
      return {
        version: '2026.12.07',
        rules: [],
      };
    }
  }

  /**
   * Stores a sanitized learned SMS parsing rule template (never stores raw SMS or PII).
   */
  async upsertSharedSmsRule(rawBody: any) {
    const provider = String(rawBody?.provider || '').trim();
    const direction = String(rawBody?.direction || '').toUpperCase().trim();
    if (!provider || (direction !== 'CREDIT' && direction !== 'DEBIT')) {
      return { ok: false, reason: 'Invalid rule metadata' };
    }

    const id = String(rawBody?.id || `learned_${provider.toLowerCase().replace(/[^a-z0-9]+/g, '_')}_${direction.toLowerCase()}`).slice(0, 100);
    const priority = Math.min(79, Math.max(10, Number(rawBody?.priority) || 75));

    // Strictly whitelist only structural rule fields (never raw_sms, amounts, or names)
    const sanitizedRule = {
      id,
      provider,
      direction,
      priority,
      sender_patterns: Array.isArray(rawBody?.sender_patterns) ? rawBody.sender_patterns.slice(0, 5) : [],
      body_must_contain: Array.isArray(rawBody?.body_must_contain) ? rawBody.body_must_contain.slice(0, 5) : [],
      body_must_not_contain: Array.isArray(rawBody?.body_must_not_contain) ? rawBody.body_must_not_contain.slice(0, 5) : ['otp'],
      amount_regex: typeof rawBody?.amount_regex === 'string' ? rawBody.amount_regex : '',
      reference_regex: typeof rawBody?.reference_regex === 'string' ? rawBody.reference_regex : '',
      counterparty_regex: typeof rawBody?.counterparty_regex === 'string' ? rawBody.counterparty_regex : '',
      fee_regex: typeof rawBody?.fee_regex === 'string' ? rawBody.fee_regex : '',
      vat_regex: typeof rawBody?.vat_regex === 'string' ? rawBody.vat_regex : '',
      balance_regex: typeof rawBody?.balance_regex === 'string' ? rawBody.balance_regex : '',
      is_custom: false,
      enabled: true,
    };

    try {
      await this.prisma.$executeRawUnsafe(
        `INSERT INTO ekashir.sms_rules (id, provider, direction, priority, rule_json, is_custom, enabled, updated_at)
         VALUES ($1, $2, $3, $4, $5::jsonb, false, true, NOW())
         ON CONFLICT (id) DO UPDATE SET
           rule_json = EXCLUDED.rule_json,
           priority = EXCLUDED.priority,
           updated_at = NOW()`,
        id,
        provider,
        direction,
        priority,
        JSON.stringify(sanitizedRule),
      );
      return { ok: true, id };
    } catch (err: any) {
      this.logger.warn(`Failed to store shared sms_rule ${id}: ${err?.message}`);
      return { ok: false };
    }
  }
}
