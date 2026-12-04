import {
  Controller,
  Get,
  Header,
  Query,
  Res,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { ReportsService } from './reports.service';
import { Response } from 'express';

@ApiTags('reports')
@Controller('reports')
export class ReportsController {
  constructor(private readonly reportsService: ReportsService) {}

  @Get('download/apk')
  @ApiOperation({ summary: 'Download RideLedger Android Release APK (Direct download for Android phone)' })
  downloadApk(@Res() res: Response) {
    const file = 'c:\\Users\\Administrator\\TaxiLedger\\mobile\\rideledger-release-signed.apk';
    return res.download(file, 'RideLedger.apk');
  }

  @Get('daily')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Daily financial reconciliation report' })
  @ApiQuery({ name: 'date', required: false, example: '2026-11-16' })
  @ApiQuery({ name: 'routeId', required: false, description: 'User-scoped route corridor ID' })
  async getDailyReport(
    @CurrentUser('id') driverId: string,
    @Query('date') date?: string,
    @Query('routeId') routeId?: string,
  ) {
    return this.reportsService.getReconciliationReport(driverId, 'daily', date, routeId);
  }

  @Get('weekly')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Weekly financial reconciliation report' })
  @ApiQuery({ name: 'date', required: false })
  @ApiQuery({ name: 'routeId', required: false, description: 'User-scoped route corridor ID' })
  async getWeeklyReport(
    @CurrentUser('id') driverId: string,
    @Query('date') date?: string,
    @Query('routeId') routeId?: string,
  ) {
    return this.reportsService.getReconciliationReport(driverId, 'weekly', date, routeId);
  }

  @Get('monthly')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Monthly financial reconciliation report' })
  @ApiQuery({ name: 'date', required: false })
  @ApiQuery({ name: 'routeId', required: false, description: 'User-scoped route corridor ID' })
  async getMonthlyReport(
    @CurrentUser('id') driverId: string,
    @Query('date') date?: string,
    @Query('routeId') routeId?: string,
  ) {
    return this.reportsService.getReconciliationReport(driverId, 'monthly', date, routeId);
  }

  @Get('export/csv')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Export daily driver reconciliation handover CSV for fleet owner' })
  @ApiQuery({ name: 'date', required: false })
  @ApiQuery({ name: 'routeId', required: false, description: 'User-scoped route corridor ID' })
  async exportCsv(
    @CurrentUser('id') driverId: string,
    @Res() res: Response,
    @Query('date') date?: string,
    @Query('routeId') routeId?: string,
  ) {
    const csvData = await this.reportsService.exportReconciliationCsv(
      driverId,
      date,
      routeId,
    );
    res.setHeader('Content-Type', 'text/csv');
    res.setHeader(
      'Content-Disposition',
      `attachment; filename=reconciliation-${date || 'today'}.csv`,
    );
    return res.send(csvData);
  }
}
