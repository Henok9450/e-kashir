import {
  Body,
  Controller,
  Get,
  Param,
  Patch,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { TripsService } from './trips.service';
import {
  ActivateRouteTripDto,
  CloseTripDto,
  CompleteTripDto,
  CreateTripDto,
  IngestActiveTripSmsDto,
} from './dto/trip.dto';

@ApiTags('trips')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('trips')
export class TripsController {
  constructor(private readonly tripsService: TripsService) {}

  @Get('active')
  @ApiOperation({ summary: 'Get the currently active journey and live Telebirr collections' })
  async getActiveTrip(@CurrentUser('id') driverId: string) {
    return this.tripsService.getActiveTrip(driverId);
  }

  @Post('activate-route/:routeId')
  @ApiOperation({ summary: 'Activate a shared taxi journey using a predefined route preset' })
  async activateRouteTrip(
    @Param('routeId') routeId: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: ActivateRouteTripDto,
  ) {
    return this.tripsService.activateRouteTrip(driverId, routeId, dto);
  }

  @Post(':id/close')
  @ApiOperation({ summary: 'Close active trip at destination, finalize collections, and prepare for next trip' })
  async closeTrip(
    @Param('id') tripId: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: CloseTripDto,
  ) {
    return this.tripsService.closeTrip(tripId, driverId, dto);
  }

  @Post()
  @ApiOperation({ summary: 'Create a new trip (offline-first local sync or direct)' })
  async createTrip(
    @CurrentUser('id') driverId: string,
    @Body() dto: CreateTripDto,
  ) {
    return this.tripsService.createTrip(driverId, dto);
  }

  @Get()
  @ApiOperation({ summary: 'Get trips with date, payment status, and fleet filtering' })
  @ApiQuery({ name: 'startDate', required: false })
  @ApiQuery({ name: 'endDate', required: false })
  @ApiQuery({ name: 'status', required: false })
  @ApiQuery({ name: 'paymentStatus', required: false })
  @ApiQuery({ name: 'fleetId', required: false })
  async getTrips(
    @CurrentUser('id') driverId: string,
    @Query() query: any,
  ) {
    return this.tripsService.getTrips(driverId, query);
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get trip details with complete financial reconciliation breakdown' })
  async getTripById(
    @Param('id') tripId: string,
    @CurrentUser('id') userId: string,
  ) {
    return this.tripsService.getTripById(tripId, userId);
  }

  @Post(':id/activate')
  @ApiOperation({ summary: 'Activate a queued/draft trip and start SMS monitoring session' })
  async activateTrip(
    @Param('id') tripId: string,
    @CurrentUser('id') driverId: string,
    @Body('deviceId') deviceId?: string,
  ) {
    return this.tripsService.activateTrip(tripId, driverId, deviceId);
  }

  @Post(':id/monitoring/sms')
  @ApiOperation({ summary: 'Ingest and automatically register incoming Telebirr payment SMS during active journey' })
  async ingestActiveTripSms(
    @Param('id') tripId: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: IngestActiveTripSmsDto,
  ) {
    return this.tripsService.ingestActiveTripSms(tripId, driverId, dto);
  }

  @Get(':id/monitoring')
  @ApiOperation({ summary: 'Get live active trip monitoring session and registered payments panel' })
  async getLiveMonitoringPanel(
    @Param('id') tripId: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.tripsService.getLiveMonitoringPanel(tripId, driverId);
  }

  @Post(':id/complete')
  @ApiOperation({ summary: 'Complete a trip, end SMS monitoring session, and record settlements' })
  async completeTrip(
    @Param('id') tripId: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: CompleteTripDto,
  ) {
    return this.tripsService.completeTrip(tripId, driverId, dto);
  }
}
