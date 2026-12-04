import {
  Body,
  Controller,
  Get,
  HttpCode,
  HttpStatus,
  Patch,
  Post,
  Req,
  UseGuards,
} from '@nestjs/common';
import {
  ApiBearerAuth,
  ApiOperation,
  ApiResponse,
  ApiTags,
} from '@nestjs/swagger';
import { AuthService } from './auth.service';
import {
  ChangePhoneRequestDto,
  ChangePhoneVerifyDto,
  CheckPhoneEligibilityDto,
  ForgotPinRequestDto,
  LoginDto,
  LoginWithOtpDto,
  LoginWithPinDto,
  RegisterUserDto,
  ResetPinDto,
  SendOtpDto,
  UpdateProfileDto,
  VerifyOtpDto,
  VerifyPinResetOtpDto,
} from './dto/auth.dto';
import { JwtAuthGuard } from './guards/jwt-auth.guard';
import { CurrentUser } from './decorators/current-user.decorator';
import { Request } from 'express';

@ApiTags('auth')
@Controller('auth')
export class AuthController {
  constructor(private readonly authService: AuthService) {}

  @Post('check-phone')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Check phone eligibility for registration; indicates if phone is already registered',
  })
  @ApiResponse({ status: 200, description: 'Eligibility check completed' })
  async checkPhone(@Body() dto: CheckPhoneEligibilityDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.checkPhoneEligibility(dto, ip);
  }

  @Post('login/pin')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Routine driver login using Phone Number and 6-digit Argon2id Security PIN (No OTP)',
  })
  @ApiResponse({ status: 200, description: 'Authentication successful, JWT tokens returned' })
  async loginWithPin(@Body() dto: LoginWithPinDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.loginWithPin(dto, ip);
  }

  @Post('pin/forgot')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Request 6-digit PIN reset OTP dispatched to linked Telegram account',
  })
  @ApiResponse({ status: 200, description: 'Reset OTP dispatched if phone exists' })
  async forgotPin(@Body() dto: ForgotPinRequestDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.forgotPinRequest(dto, ip);
  }

  @Post('pin/verify-reset-otp')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Verify Telegram reset OTP and receive temporary 10-minute pinResetToken',
  })
  @ApiResponse({ status: 200, description: 'OTP verified, reset token granted' })
  async verifyPinResetOtp(@Body() dto: VerifyPinResetOtpDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.verifyPinResetOtp(dto, ip);
  }

  @Post('pin/reset')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Set new 6-digit PIN using validated pinResetToken',
  })
  @ApiResponse({ status: 200, description: 'PIN updated successfully' })
  async resetPin(@Body() dto: ResetPinDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.resetPin(dto, ip);
  }

  @Post('otp/send')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Request 6-digit verification code with rate-limiting, 60s cooldown & Ethiopian E.164 normalization',
  })
  @ApiResponse({ status: 200, description: 'OTP dispatched successfully' })
  async sendOtp(@Body() dto: SendOtpDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.sendOtp(dto, ip);
  }

  @Post('otp/verify')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Verify 6-digit OTP code before proceeding to registration or login',
  })
  @ApiResponse({ status: 200, description: 'Code verified successfully' })
  async verifyOtp(@Body() dto: VerifyOtpDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.verifyOtp(dto, ip);
  }

  @Post('register')
  @ApiOperation({
    summary: 'Complete driver registration with verified phone, profile creation, and initial trial subscription',
  })
  @ApiResponse({ status: 201, description: 'Account successfully registered and verified' })
  async register(@Body() dto: RegisterUserDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.register(dto, ip);
  }

  @Post('login/otp')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary: 'Passwordless login using registered phone number and verified OTP',
  })
  @ApiResponse({ status: 200, description: 'Tokens, profile and subscription status' })
  async loginWithOtp(@Body() dto: LoginWithOtpDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.loginWithOtp(dto, ip);
  }

  @Post('login')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Login with registered phone number and password' })
  @ApiResponse({ status: 200, description: 'Tokens, profile and subscription status' })
  async login(@Body() dto: LoginDto, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.login(dto, ip);
  }

  @Get('profile')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Get current user profile, verification status, and subscription status' })
  async getProfile(@CurrentUser('id') userId: string) {
    return this.authService.getProfile(userId);
  }

  @Patch('profile')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Update driver profile details (name, preferred language, driver type)' })
  async updateProfile(
    @CurrentUser('id') userId: string,
    @Body() dto: UpdateProfileDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.updateProfile(userId, dto, ip);
  }

  @Post('change-phone/request-otp')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Request OTP to change registered phone number' })
  async requestPhoneChangeOtp(
    @CurrentUser('id') userId: string,
    @Body() dto: ChangePhoneRequestDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.requestPhoneChangeOtp(userId, dto, ip);
  }

  @Post('change-phone/verify')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Verify OTP and complete registered phone number change' })
  async verifyAndChangePhone(
    @CurrentUser('id') userId: string,
    @Body() dto: ChangePhoneVerifyDto,
    @Req() req: Request,
  ) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.verifyAndChangePhone(userId, dto, ip);
  }

  @Post('logout')
  @UseGuards(JwtAuthGuard)
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Log out current session and record audit event' })
  async logout(@CurrentUser('id') userId: string, @Req() req: Request) {
    const ip = req.ip || req.socket.remoteAddress;
    return this.authService.logout(userId, ip);
  }
}
