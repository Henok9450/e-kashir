import {
  Body,
  Controller,
  Get,
  Param,
  Post,
  Query,
  Req,
  Res,
  UseGuards,
} from '@nestjs/common';
import {
  ApiBearerAuth,
  ApiOperation,
  ApiResponse,
  ApiTags,
} from '@nestjs/swagger';
import { SubscriptionsService } from './subscriptions.service';
import {
  AdminApprovePaymentOrderDto,
  AdminRejectPaymentOrderDto,
  CreatePaymentOrderDto,
  SelectPlanDto,
  SubmitSubscriptionPaymentDto,
  VerifySubscriptionPaymentDto,
} from './dto/subscriptions.dto';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { RolesGuard } from '../auth/guards/roles.guard';
import { Roles } from '../auth/decorators/roles.decorator';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { Request, Response } from 'express';

@ApiTags('subscriptions')
@Controller('subscriptions')
export class SubscriptionsController {
  constructor(private readonly subscriptionsService: SubscriptionsService) {}

  @Get('plans')
  @ApiOperation({ summary: 'List all available subscription plans with ETB prices & features' })
  @ApiResponse({ status: 200, description: 'List of subscription plans' })
  async getPlans() {
    return this.subscriptionsService.getPlans();
  }

  @Get('my')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Get current user subscription status, days remaining & entitlements' })
  async getMySubscription(@CurrentUser('id') userId: string) {
    return this.subscriptionsService.getMySubscription(userId);
  }

  @Post('select-plan')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Select a subscription plan (activates free trial or sets pending payment)' })
  async selectPlan(
    @CurrentUser('id') userId: string,
    @Body() dto: SelectPlanDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.selectPlan(userId, dto, ip);
  }

  @Post('payment/submit')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Submit Telebirr / CBE payment reference for subscription verification' })
  async submitPayment(
    @CurrentUser('id') userId: string,
    @Body() dto: SubmitSubscriptionPaymentDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.submitPayment(userId, dto, ip);
  }

  @Post('payment/verify')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin approval endpoint to verify and activate subscription payments' })
  async verifyPayment(
    @CurrentUser('id') adminUserId: string,
    @Body() dto: VerifySubscriptionPaymentDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.verifyPayment(adminUserId, dto, ip);
  }

  // --- TELEGRAM-LINKED PAYMENT ORDERS & EVIDENCE APIS ---

  @Post('orders')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Create a unique payment order for manual Telebirr/Bank subscription payment' })
  async createPaymentOrder(
    @CurrentUser('id') userId: string,
    @Body() dto: CreatePaymentOrderDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.createPaymentOrder(userId, dto, ip);
  }

  @Get('orders/my')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'List all payment orders created by authenticated driver' })
  async getMyPaymentOrders(@CurrentUser('id') userId: string) {
    return this.subscriptionsService.getMyPaymentOrders(userId);
  }

  @Get('orders/reference/:ref')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Get payment order status and review details by order reference' })
  async getPaymentOrderByReference(
    @CurrentUser('id') userId: string,
    @Param('ref') ref: string,
  ) {
    return this.subscriptionsService.getPaymentOrderByReference(userId, ref);
  }

  // --- ADMIN MANUAL VERIFICATION & PLATFORM OVERVIEW ENDPOINTS ---

  @Get('admin/overview')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin view: Platform SaaS overview, subscription counts, revenue, and app usage' })
  async adminGetOverview() {
    return this.subscriptionsService.adminGetOverview();
  }

  @Get('admin/drivers')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin view: List all registered drivers with subscription and app usage status' })
  async adminListDrivers() {
    return this.subscriptionsService.adminListDrivers();
  }

  @Get('admin/orders')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin view: List all customer payment orders awaiting review or historic' })
  async adminListOrders(@Query('status') status?: string) {
    return this.subscriptionsService.adminListOrders(status);
  }

  @Get('admin/orders/:id/evidence/:evidenceId')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin view: Securely retrieve submitted payment receipt image' })
  async adminGetEvidenceImage(
    @Param('id') orderId: string,
    @Param('evidenceId') evidenceId: string,
    @Res() res: Response,
  ) {
    const filePath = await this.subscriptionsService.getEvidenceFilePath(orderId, evidenceId);
    res.sendFile(filePath);
  }

  @Post('admin/orders/:id/approve')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin action: Manually approve verified payment order and atomically activate subscription' })
  async adminApproveOrder(
    @CurrentUser('id') adminUserId: string,
    @Param('id') orderId: string,
    @Body() dto: AdminApprovePaymentOrderDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.adminApproveOrder(adminUserId, orderId, dto, ip);
  }

  @Post('admin/orders/:id/reject')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin action: Manually reject payment order with explanation' })
  async adminRejectOrder(
    @CurrentUser('id') adminUserId: string,
    @Param('id') orderId: string,
    @Body() dto: AdminRejectPaymentOrderDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.subscriptionsService.adminRejectOrder(adminUserId, orderId, dto, ip);
  }
}
