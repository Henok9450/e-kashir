import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import * as crypto from 'crypto';

@Injectable()
export class FleetsService {
  constructor(private readonly prisma: PrismaService) {}

  async createFleet(
    ownerId: string,
    dto: { name: string; contactPhone: string; contactEmail?: string },
  ) {
    const code = `FL-${crypto.randomBytes(3).toString('hex').toUpperCase()}`;

    const fleet = await this.prisma.fleet.create({
      data: {
        name: dto.name,
        code,
        contactPhone: dto.contactPhone,
        contactEmail: dto.contactEmail,
        ownerId,
        members: {
          create: {
            userId: ownerId,
            role: 'OWNER',
            status: 'ACTIVE',
          },
        },
      },
      include: { members: true, vehicles: true },
    });

    return fleet;
  }

  async getMyFleets(userId: string) {
    return this.prisma.fleet.findMany({
      where: {
        OR: [
          { ownerId: userId },
          { members: { some: { userId } } },
        ],
      },
      include: {
        members: { include: { user: { select: { id: true, fullName: true, phoneNumber: true } } } },
        vehicles: true,
        _count: { select: { trips: true, vehicles: true, members: true } },
      },
    });
  }

  async addVehicleToFleet(
    fleetId: string,
    ownerId: string,
    dto: {
      registrationNumber: string;
      make: string;
      model: string;
      year?: number;
      vehicleType?: string;
    },
  ) {
    await this.verifyFleetOwnership(fleetId, ownerId);

    const vehicle = await this.prisma.vehicle.create({
      data: {
        registrationNumber: dto.registrationNumber,
        make: dto.make,
        model: dto.model,
        year: dto.year,
        vehicleType: dto.vehicleType || 'TAXI',
        ownerId,
        fleetId,
      },
    });

    return vehicle;
  }

  async inviteDriverToFleet(
    fleetId: string,
    ownerId: string,
    dto: { phoneNumber: string; assignedVehicleId?: string },
  ) {
    await this.verifyFleetOwnership(fleetId, ownerId);

    const driver = await this.prisma.user.findUnique({
      where: { phoneNumber: dto.phoneNumber },
    });

    if (!driver) {
      throw new NotFoundException(
        `Driver with phone ${dto.phoneNumber} not found in RideLedger`,
      );
    }

    const member = await this.prisma.fleetMember.upsert({
      where: {
        fleetId_userId: {
          fleetId,
          userId: driver.id,
        },
      },
      create: {
        fleetId,
        userId: driver.id,
        role: 'DRIVER',
        status: 'ACTIVE',
        assignedVehicleId: dto.assignedVehicleId,
      },
      update: {
        status: 'ACTIVE',
        assignedVehicleId: dto.assignedVehicleId,
      },
    });

    return member;
  }

  async getFleetPerformance(fleetId: string, userId: string) {
    await this.verifyFleetAccess(fleetId, userId);

    const [trips, expenses, fleet] = await Promise.all([
      this.prisma.trip.findMany({
        where: { fleetId },
        include: {
          cashCollections: true,
          paymentAllocations: { where: { status: 'CONFIRMED' } },
          driver: { select: { id: true, fullName: true, phoneNumber: true } },
        },
      }),
      this.prisma.expense.findMany({ where: { fleetId } }),
      this.prisma.fleet.findUnique({
        where: { id: fleetId },
        include: {
          members: {
            include: {
              user: { select: { id: true, fullName: true, phoneNumber: true } },
            },
          },
          vehicles: true,
        },
      }),
    ]);

    const totalFaresCents = trips.reduce((s, t) => s + t.agreedFareCents, 0);
    const totalCashCents = trips.reduce(
      (s, t) =>
        s + t.cashCollections.reduce((cs, c) => cs + c.amountCents, 0),
      0,
    );
    const totalDigitalCents = trips.reduce(
      (s, t) =>
        s + t.paymentAllocations.reduce((as, a) => as + a.allocatedCents, 0),
      0,
    );
    const totalCollectionsCents = totalCashCents + totalDigitalCents;
    const totalExpensesCents = expenses.reduce((s, e) => s + e.amountCents, 0);
    const outstandingCents = Math.max(0, totalFaresCents - totalCollectionsCents);
    const netEarningsCents = totalCollectionsCents - totalExpensesCents;

    return {
      fleet,
      metrics: {
        totalTrips: trips.length,
        totalFaresETB: (totalFaresCents / 100).toFixed(2),
        totalCollectionsETB: (totalCollectionsCents / 100).toFixed(2),
        totalCashETB: (totalCashCents / 100).toFixed(2),
        totalDigitalETB: (totalDigitalCents / 100).toFixed(2),
        outstandingETB: (outstandingCents / 100).toFixed(2),
        totalExpensesETB: (totalExpensesCents / 100).toFixed(2),
        netEarningsETB: (netEarningsCents / 100).toFixed(2),
      },
    };
  }

  private async verifyFleetOwnership(fleetId: string, userId: string) {
    const fleet = await this.prisma.fleet.findUnique({ where: { id: fleetId } });
    if (!fleet) throw new NotFoundException('Fleet not found');
    if (fleet.ownerId !== userId) {
      throw new ForbiddenException('Only the fleet owner can manage fleet assets');
    }
    return fleet;
  }

  private async verifyFleetAccess(fleetId: string, userId: string) {
    const fleet = await this.prisma.fleet.findUnique({
      where: { id: fleetId },
      include: { members: true },
    });
    if (!fleet) throw new NotFoundException('Fleet not found');
    const isMember =
      fleet.ownerId === userId || fleet.members.some((m) => m.userId === userId);
    if (!isMember) {
      throw new ForbiddenException('Access denied to this fleet tenant data');
    }
    return fleet;
  }
}
