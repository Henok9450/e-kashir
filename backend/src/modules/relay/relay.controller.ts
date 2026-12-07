import { Body, Controller, Get, Post, Query, UseGuards } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { RelayService } from './relay.service';

@ApiTags('relay')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('relay')
export class RelayController {
  constructor(private readonly relayService: RelayService) {}

  @Post('shop-code')
  @ApiOperation({ summary: 'Owner generates or fetches 6-digit Shop Pairing Code' })
  async getOrCreateShopCode(
    @CurrentUser('id') userId: string,
    @Body() body: { shopName?: string },
  ) {
    return this.relayService.getOrCreateShopCode(userId, body?.shopName);
  }

  @Post('join')
  @ApiOperation({ summary: 'Cashier joins Owner shop using 6-digit Shop Code' })
  async joinShop(
    @CurrentUser('id') userId: string,
    @CurrentUser('phoneNumber') phoneNumber: string,
    @CurrentUser('fullName') fullName: string,
    @Body() body: { shopCode: string },
  ) {
    return this.relayService.joinShopByCode(userId, phoneNumber, fullName, body?.shopCode);
  }

  @Get('status')
  @ApiOperation({ summary: 'Get Owner/Cashier shop pairing status' })
  async getStatus(@CurrentUser('id') userId: string) {
    return this.relayService.getRelayStatus(userId);
  }

  @Post('publish')
  @ApiOperation({ summary: 'Owner device relays sanitized CREDIT confirmation to shop cashiers' })
  async publish(@CurrentUser('id') userId: string, @Body() body: any) {
    return this.relayService.publishPayment(userId, body);
  }

  @Post('retract')
  @ApiOperation({ summary: 'Owner marks a relayed transaction as Personal and retracts it from Cashier feed' })
  async retract(@CurrentUser('id') userId: string, @Body() body: { reference: string }) {
    return this.relayService.retractPayment(userId, body?.reference);
  }

  @Get('pending')
  @ApiOperation({ summary: 'Cashier device polls for new, unclaimed, or retracted payment confirmations' })
  async getPending(
    @CurrentUser('id') userId: string,
    @Query('sinceMs') sinceMs?: string,
  ) {
    return this.relayService.getPendingEventsForMember(userId, Number(sinceMs) || 0);
  }

  @Post('expect')
  @ApiOperation({ summary: 'Cashier registers an expected incoming payment amount for auto-routing' })
  async expectPayment(
    @CurrentUser('id') userId: string,
    @CurrentUser('fullName') fullName: string,
    @Body() body: { amountCents: number },
  ) {
    return this.relayService.createExpectIntent(userId, fullName, Number(body?.amountCents) || 0);
  }

  @Post('claim')
  @ApiOperation({ summary: 'Cashier atomically claims an unclaimed shop payment' })
  async claimPayment(
    @CurrentUser('id') userId: string,
    @CurrentUser('fullName') fullName: string,
    @Body() body: { eventId: string },
  ) {
    return this.relayService.claimRelayEvent(userId, fullName, body?.eventId);
  }

  @Get('cashiers')
  @ApiOperation({ summary: 'Owner lists all cashiers joined to their shop' })
  async listCashiers(@CurrentUser('id') ownerUserId: string) {
    return this.relayService.listCashiers(ownerUserId);
  }

  @Post('cashiers/update')
  @ApiOperation({ summary: 'Owner renames or pauses/resumes a joined cashier' })
  async updateCashier(
    @CurrentUser('id') ownerUserId: string,
    @Body() body: { memberId: string; fullName?: string; isActive?: boolean },
  ) {
    return this.relayService.updateCashier(ownerUserId, body?.memberId, body?.fullName, body?.isActive);
  }

  @Post('cashiers/remove')
  @ApiOperation({ summary: 'Owner removes a cashier from their shop' })
  async removeCashier(
    @CurrentUser('id') ownerUserId: string,
    @Body() body: { memberId: string },
  ) {
    return this.relayService.removeCashier(ownerUserId, body?.memberId);
  }
}
