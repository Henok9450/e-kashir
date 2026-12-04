import {
  Body,
  Controller,
  ForbiddenException,
  Get,
  Headers,
  HttpCode,
  HttpStatus,
  Post,
  UnauthorizedException,
} from '@nestjs/common';
import { ApiOperation, ApiResponse, ApiTags } from '@nestjs/swagger';
import { TelegramService } from './telegram.service';
import { RequestLinkDto, TelegramUpdate } from './dto/telegram.dto';

@ApiTags('telegram')
@Controller('telegram')
export class TelegramController {
  constructor(private readonly telegramService: TelegramService) {}

  @Get('info')
  @ApiOperation({ summary: 'Get official RideLedger Telegram bot configuration' })
  getBotInfo() {
    return {
      botUsername: this.telegramService.getBotUsername(),
      service: 'RideLedger Official Telegram Bot',
      version: '1.0.0',
    };
  }

  @Post('request-link')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary:
      'Generate temporary secure Telegram linking token for driver phone verification',
  })
  @ApiResponse({
    status: 200,
    description: 'Linking token and deep link generated successfully',
  })
  async requestLink(@Body() dto: RequestLinkDto) {
    return this.telegramService.createLinkingToken(
      dto.phoneNumber,
      undefined,
      dto.purpose || 'REGISTRATION',
    );
  }

  @Post('webhook')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({ summary: 'Telegram Bot API webhook update receiver' })
  async handleWebhook(
    @Body() update: TelegramUpdate,
    @Headers('x-telegram-bot-api-secret-token') secretHeader?: string,
  ) {
    const configuredSecret = this.telegramService.getWebhookSecret();
    if (configuredSecret && (!secretHeader || secretHeader !== configuredSecret)) {
      throw new UnauthorizedException('Invalid Telegram webhook secret token');
    }

    return this.telegramService.handleWebhookUpdate(update);
  }

  @Post('dev/simulate-message')
  @HttpCode(HttpStatus.OK)
  @ApiOperation({
    summary:
      'Simulate an incoming Telegram message for automated testing & development',
  })
  async devSimulateMessage(@Body() update: TelegramUpdate) {
    if (process.env.NODE_ENV === 'production' && process.env.ALLOW_DEV_SIMULATE !== 'true') {
      throw new ForbiddenException('Endpoint disabled in production environment');
    }
    return this.telegramService.handleWebhookUpdate(update);
  }
}
