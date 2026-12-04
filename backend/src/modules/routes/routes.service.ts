import {
  BadRequestException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { CreateRoutePresetDto, UpdateRoutePresetDto } from './dto/route.dto';

@Injectable()
export class RoutesService {
  constructor(private readonly prisma: PrismaService) {}

  async getRoutes(driverId: string) {
    const routes = await this.prisma.routePreset.findMany({
      where: { driverId, isActive: true },
      include: {
        trips: {
          select: {
            id: true,
            telebirrCollectionCents: true,
            telebirrTransactionCount: true,
            durationSeconds: true,
            startTime: true,
            completionTime: true,
          },
        },
      },
      orderBy: [
        { isFavorite: 'desc' },
        { sortOrder: 'asc' },
        { lastUsedAt: 'desc' },
      ],
    });

    return routes.map((r) => {
      const totalJourneys = r.trips.length;
      const totalTelebirrCents = r.trips.reduce((sum, t) => sum + (t.telebirrCollectionCents || 0), 0);
      const totalTransactions = r.trips.reduce((sum, t) => sum + (t.telebirrTransactionCount || 0), 0);
      const avgDurationSeconds = totalJourneys > 0
        ? Math.round(r.trips.reduce((sum, t) => sum + (t.durationSeconds || 0), 0) / totalJourneys)
        : 0;

      return {
        id: r.id,
        driverId: r.driverId,
        name: r.name,
        startLocation: r.startLocation,
        destination: r.destination,
        intermediateStops: r.intermediateStops,
        description: r.description,
        defaultFareCents: r.defaultFareCents,
        defaultFareETB: r.defaultFareCents ? (r.defaultFareCents / 100).toFixed(2) : null,
        isFavorite: r.isFavorite,
        isActive: r.isActive,
        sortOrder: r.sortOrder,
        tripsCount: totalJourneys || r.tripsCount,
        lastUsedAt: r.lastUsedAt,
        performance: {
          totalJourneys,
          totalTelebirrETB: (totalTelebirrCents / 100).toFixed(2),
          totalTelebirrCents,
          totalTransactions,
          avgDurationMinutes: Math.round(avgDurationSeconds / 60),
        },
      };
    });
  }

  async getRouteById(routeId: string, driverId: string) {
    const route = await this.prisma.routePreset.findFirst({
      where: { id: routeId, driverId },
      include: {
        trips: {
          orderBy: { startTime: 'desc' },
          take: 10,
        },
      },
    });

    if (!route) {
      throw new NotFoundException(`Route preset ${routeId} not found`);
    }

    return route;
  }

  async createRoute(driverId: string, dto: CreateRoutePresetDto) {
    const count = await this.prisma.routePreset.count({ where: { driverId } });

    const route = await this.prisma.routePreset.create({
      data: {
        driverId,
        name: dto.name,
        startLocation: dto.startLocation,
        destination: dto.destination,
        intermediateStops: dto.intermediateStops,
        description: dto.description,
        defaultFareCents: dto.defaultFareCents,
        isFavorite: dto.isFavorite || false,
        sortOrder: count + 1,
      },
    });

    // Auto-create reverse return route (B -> A) for two-way shared taxi drivers
    const startTrim = dto.startLocation.trim();
    const destTrim = dto.destination.trim();
    if (startTrim.toLowerCase() !== destTrim.toLowerCase()) {
      const existingReverse = await this.prisma.routePreset.findFirst({
        where: {
          driverId,
          isActive: true,
          startLocation: { equals: destTrim, mode: 'insensitive' },
          destination: { equals: startTrim, mode: 'insensitive' },
        },
      });

      if (!existingReverse) {
        const reversedStops = dto.intermediateStops
          ? dto.intermediateStops
              .split(',')
              .map((s) => s.trim())
              .filter(Boolean)
              .reverse()
              .join(', ')
          : dto.intermediateStops;

        await this.prisma.routePreset.create({
          data: {
            driverId,
            name: `${destTrim} → ${startTrim}`,
            startLocation: destTrim,
            destination: startTrim,
            intermediateStops: reversedStops,
            description: dto.description,
            defaultFareCents: dto.defaultFareCents,
            isFavorite: dto.isFavorite || false,
            sortOrder: count + 2,
          },
        });
      }
    }

    return route;
  }

  async updateRoute(routeId: string, driverId: string, dto: UpdateRoutePresetDto) {
    await this.getRouteById(routeId, driverId);

    const updated = await this.prisma.routePreset.update({
      where: { id: routeId },
      data: {
        name: dto.name,
        startLocation: dto.startLocation,
        destination: dto.destination,
        intermediateStops: dto.intermediateStops,
        description: dto.description,
        defaultFareCents: dto.defaultFareCents,
        isFavorite: dto.isFavorite,
        isActive: dto.isActive,
      },
    });

    return updated;
  }

  async deleteRoute(routeId: string, driverId: string) {
    await this.getRouteById(routeId, driverId);

    // Soft-delete so historical trips referencing it remain fully intact
    return this.prisma.routePreset.update({
      where: { id: routeId },
      data: { isActive: false },
    });
  }

  async toggleFavorite(routeId: string, driverId: string) {
    const route = await this.getRouteById(routeId, driverId);

    return this.prisma.routePreset.update({
      where: { id: routeId },
      data: { isFavorite: !route.isFavorite },
    });
  }

  async duplicateRoute(routeId: string, driverId: string) {
    const original = await this.getRouteById(routeId, driverId);

    return this.prisma.routePreset.create({
      data: {
        driverId,
        name: `${original.name} (Copy)`,
        startLocation: original.startLocation,
        destination: original.destination,
        intermediateStops: original.intermediateStops,
        description: original.description,
        defaultFareCents: original.defaultFareCents,
        isFavorite: false,
        sortOrder: original.sortOrder + 1,
      },
    });
  }

  async getQuickRepeat(driverId: string) {
    const lastUsedRoute = await this.prisma.routePreset.findFirst({
      where: { driverId, isActive: true },
      orderBy: { lastUsedAt: 'desc' },
    });

    if (lastUsedRoute) {
      return lastUsedRoute;
    }

    // Fallback to first favorite
    return this.prisma.routePreset.findFirst({
      where: { driverId, isActive: true },
      orderBy: [{ isFavorite: 'desc' }, { sortOrder: 'asc' }],
    });
  }
}
