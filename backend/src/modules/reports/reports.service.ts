import { ForbiddenException, Injectable } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';

@Injectable()
export class ReportsService {
  constructor(private readonly prisma: PrismaService) {}

  async getReconciliationReport(
    driverId: string,
    period: 'daily' | 'weekly' | 'monthly',
    customDate?: string,
    routeId?: string,
  ) {
    const targetDate = customDate ? new Date(customDate) : new Date();
    let startDate: Date;
    let endDate: Date;

    if (period === 'daily') {
      startDate = new Date(targetDate.getFullYear(), targetDate.getMonth(), targetDate.getDate(), 0, 0, 0);
      endDate = new Date(targetDate.getFullYear(), targetDate.getMonth(), targetDate.getDate(), 23, 59, 59);
    } else if (period === 'weekly') {
      const day = targetDate.getDay();
      const diff = targetDate.getDate() - day + (day === 0 ? -6 : 1); // Monday
      startDate = new Date(targetDate.setDate(diff));
      startDate.setHours(0, 0, 0, 0);
      endDate = new Date(startDate);
      endDate.setDate(startDate.getDate() + 6);
      endDate.setHours(23, 59, 59, 999);
    } else {
      // monthly
      startDate = new Date(targetDate.getFullYear(), targetDate.getMonth(), 1, 0, 0, 0);
      endDate = new Date(targetDate.getFullYear(), targetDate.getMonth() + 1, 0, 23, 59, 59);
    }

    // Strict Security & Ownership Verification:
    // If a routeId is supplied, verify it exists and strictly belongs to the authenticated driver
    let targetRouteName: string | null = null;
    if (routeId && routeId !== 'ALL') {
      const ownedRoute = await this.prisma.routePreset.findFirst({
        where: {
          id: routeId,
          driverId,
        },
      });

      if (!ownedRoute) {
        // Also check if routeId was passed as a route name belonging to this driver
        const routeByName = await this.prisma.routePreset.findFirst({
          where: {
            name: { equals: routeId, mode: 'insensitive' },
            driverId,
          },
        });
        if (!routeByName) {
          throw new ForbiddenException(
            'Access denied: The requested route corridor does not belong to the authenticated driver.',
          );
        }
        targetRouteName = routeByName.name;
      } else {
        targetRouteName = ownedRoute.name;
      }
    }

    const tripWhere: any = {
      driverId,
      startTime: { gte: startDate, lte: endDate },
    };

    if (routeId && routeId !== 'ALL') {
      tripWhere.OR = [
        { routePresetId: routeId },
        ...(targetRouteName ? [{ routeName: targetRouteName }] : []),
      ];
    }

    const [trips, expenses, transactions] = await Promise.all([
      this.prisma.trip.findMany({
        where: tripWhere,
        include: {
          cashCollections: true,
          paymentAllocations: {
            where: { status: 'CONFIRMED' },
            include: { transaction: true },
          },
        },
      }),
      this.prisma.expense.findMany({
        where: {
          driverId,
          expenseDate: { gte: startDate, lte: endDate },
        },
      }),
      this.prisma.transaction.findMany({
        where: {
          driverId,
          transactionTimestamp: { gte: startDate, lte: endDate },
        },
        include: { paymentAllocations: { where: { status: 'CONFIRMED' } } },
      }),
    ]);

    // Financial Metrics
    const completedTrips = trips.filter((t) => t.status === 'COMPLETED');
    const totalTripRevenueCents = completedTrips.reduce((s, t) => {
      const tripSum = (t.telebirrCollectionCents || 0) + (t.cashCents || 0);
      return s + (tripSum > 0 ? tripSum : (t.agreedFareCents || 0));
    }, 0);

    const cashCollectionsCents = trips.reduce(
      (sum, t) => {
        const cashListSum = t.cashCollections.reduce((cs, c) => cs + c.amountCents, 0);
        return sum + Math.max(cashListSum, t.cashCents || 0);
      },
      0,
    );

    const digitalCollectionsCents = trips.reduce(
      (sum, t) => {
        const allocSum = t.paymentAllocations.reduce((as, a) => as + a.allocatedCents, 0);
        return sum + Math.max(allocSum, t.telebirrCollectionCents || 0);
      },
      0,
    );

    const totalCollectionsCents = cashCollectionsCents + digitalCollectionsCents;
    const outstandingBalanceCents = Math.max(0, totalTripRevenueCents - totalCollectionsCents);
    const totalExpensesCents = expenses.reduce((s, e) => s + e.amountCents, 0);
    const netEarningsCents = totalCollectionsCents - totalExpensesCents;

    // Unmatched transactions calculation
    const unmatchedTransactions = transactions.filter((tx) => {
      const allocated = tx.paymentAllocations.reduce((s, a) => s + a.allocatedCents, 0);
      return allocated < tx.amountCents;
    });

    const expensesByCategory = expenses.reduce((acc: any, e) => {
      acc[e.category] = (acc[e.category] || 0) + e.amountCents;
      return acc;
    }, {});

    return {
      period,
      startDate: startDate.toISOString(),
      endDate: endDate.toISOString(),
      telebirrGrossCents: digitalCollectionsCents,
      totalGrossRevenueCents: totalCollectionsCents,
      netDriverTakeHomeCents: netEarningsCents,
      summary: {
        completedTripsCount: completedTrips.length,
        totalTripsCount: trips.length,
        totalTripRevenueETB: (totalTripRevenueCents / 100).toFixed(2),
        cashCollectionsETB: (cashCollectionsCents / 100).toFixed(2),
        digitalCollectionsETB: (digitalCollectionsCents / 100).toFixed(2),
        totalCollectionsETB: (totalCollectionsCents / 100).toFixed(2),
        outstandingBalanceETB: (outstandingBalanceCents / 100).toFixed(2),
        totalExpensesETB: (totalExpensesCents / 100).toFixed(2),
        netEarningsETB: (netEarningsCents / 100).toFixed(2),
        unmatchedTransactionsCount: unmatchedTransactions.length,
        currency: 'ETB',
      },
      rawCents: {
        totalTripRevenueCents,
        telebirrGrossCents: digitalCollectionsCents,
        totalGrossRevenueCents: totalCollectionsCents,
        cashCollectionsCents,
        digitalCollectionsCents,
        totalCollectionsCents,
        outstandingBalanceCents,
        totalExpensesCents,
        netEarningsCents,
        netDriverTakeHomeCents: netEarningsCents,
      },
      expensesByCategory: Object.keys(expensesByCategory).map((cat) => ({
        category: cat,
        amountETB: (expensesByCategory[cat] / 100).toFixed(2),
      })),
      tripsSummary: completedTrips.map((t) => ({
        id: t.id,
        pickup: t.pickupLocation,
        destination: t.destinationLocation,
        fareETB: (t.agreedFareCents / 100).toFixed(2),
        status: t.paymentStatus,
        expectedMethod: t.expectedMethod,
        completionTime: t.completionTime,
      })),
    };
  }

  async exportReconciliationCsv(driverId: string, customDate?: string, routeId?: string) {
    const report = await this.getReconciliationReport(driverId, 'daily', customDate, routeId);

    const lines: string[] = [];
    lines.push('RideLedger Ethiopian Driver Daily Reconciliation Report');
    lines.push(`Period,${report.period}`);
    lines.push(`Date,${report.startDate.slice(0, 10)}`);
    lines.push('');
    lines.push('METRIC,AMOUNT (ETB)');
    lines.push(`Total Completed Trips,${report.summary.completedTripsCount}`);
    lines.push(`Total Trip Revenue,${report.summary.totalTripRevenueETB}`);
    lines.push(`Cash Received,${report.summary.cashCollectionsETB}`);
    lines.push(`Digital Received (Telebirr/Bank),${report.summary.digitalCollectionsETB}`);
    lines.push(`Total Collections,${report.summary.totalCollectionsETB}`);
    lines.push(`Outstanding Balance,${report.summary.outstandingBalanceETB}`);
    lines.push(`Total Operating Expenses,${report.summary.totalExpensesETB}`);
    lines.push(`Net Cash Earnings,${report.summary.netEarningsETB}`);
    lines.push('');
    lines.push('TRIP DETAILS');
    lines.push('Trip ID,Pickup,Destination,Fare (ETB),Payment Status,Time');

    for (const t of report.tripsSummary) {
      lines.push(
        `"${t.id}","${t.pickup}","${t.destination}",${t.fareETB},${t.status},"${t.completionTime}"`,
      );
    }

    return lines.join('\n');
  }
}
