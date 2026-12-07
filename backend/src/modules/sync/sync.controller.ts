import {
  Body,
  Controller,
  Get,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { SubscriptionGuard } from '../subscriptions/guards/subscription.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { SyncService } from './sync.service';
import { SyncPushDto } from './dto/sync.dto';

@ApiTags('sync')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('sync')
export class SyncController {
  constructor(private readonly syncService: SyncService) {}

  @Post('push')
  @UseGuards(SubscriptionGuard)
  @ApiOperation({
    summary: 'Push batch of trips, Telebirr payments, and cash collections from Android SQLite to Supabase (Requires Active Subscription)',
  })
  async pushBatch(
    @CurrentUser('id') driverId: string,
    @Body() dto: SyncPushDto,
  ) {
    return this.syncService.pushBatch(driverId, dto);
  }

  @Get('pull')
  @ApiOperation({
    summary: 'Pull cloud history and transactions for the driver from Supabase',
  })
  async pullHistory(@CurrentUser('id') driverId: string) {
    return this.syncService.pullHistory(driverId);
  }

  @Get('summary')
  @ApiOperation({
    summary: 'Get consolidated server-side financial report from Supabase',
  })
  @ApiQuery({ name: 'startDate', required: false })
  @ApiQuery({ name: 'endDate', required: false })
  async getSummary(
    @CurrentUser('id') driverId: string,
    @Query('startDate') startDate?: string,
    @Query('endDate') endDate?: string,
  ) {
    return this.syncService.getSummary(driverId, startDate, endDate);
  }

  @Get('sms-rules')
  @ApiOperation({
    summary: 'Fetch shared dynamic SMS parsing rules registry (rules only, zero SMS data)',
  })
  async getSmsRules() {
    return this.syncService.getSmsRules();
  }

  @Post('sms-rules')
  @ApiOperation({
    summary: 'Share a sanitized learned SMS parsing rule template across devices (no raw SMS or PII)',
  })
  async shareSmsRule(@Body() body: any) {
    return this.syncService.upsertSharedSmsRule(body);
  }
}
