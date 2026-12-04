import {
  Body,
  Controller,
  Get,
  Param,
  Post,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { FleetsService } from './fleets.service';

@ApiTags('fleets')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('fleets')
export class FleetsController {
  constructor(private readonly fleetsService: FleetsService) {}

  @Post()
  @ApiOperation({ summary: 'Create a new taxi or ride fleet' })
  async createFleet(
    @CurrentUser('id') ownerId: string,
    @Body() dto: { name: string; contactPhone: string; contactEmail?: string },
  ) {
    return this.fleetsService.createFleet(ownerId, dto);
  }

  @Get()
  @ApiOperation({ summary: 'List fleets associated with current user' })
  async getMyFleets(@CurrentUser('id') userId: string) {
    return this.fleetsService.getMyFleets(userId);
  }

  @Post(':id/vehicles')
  @ApiOperation({ summary: 'Register a vehicle under a fleet' })
  async addVehicle(
    @Param('id') fleetId: string,
    @CurrentUser('id') ownerId: string,
    @Body()
    dto: {
      registrationNumber: string;
      make: string;
      model: string;
      year?: number;
      vehicleType?: string;
    },
  ) {
    return this.fleetsService.addVehicleToFleet(fleetId, ownerId, dto);
  }

  @Post(':id/drivers')
  @ApiOperation({ summary: 'Invite or assign driver to fleet and vehicle' })
  async inviteDriver(
    @Param('id') fleetId: string,
    @CurrentUser('id') ownerId: string,
    @Body() dto: { phoneNumber: string; assignedVehicleId?: string },
  ) {
    return this.fleetsService.inviteDriverToFleet(fleetId, ownerId, dto);
  }

  @Get(':id/performance')
  @ApiOperation({ summary: 'Get fleet financial performance and reconciliation metrics' })
  async getPerformance(
    @Param('id') fleetId: string,
    @CurrentUser('id') userId: string,
  ) {
    return this.fleetsService.getFleetPerformance(fleetId, userId);
  }
}
