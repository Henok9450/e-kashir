import { Controller, Get, Query, Res, HttpStatus } from '@nestjs/common';
import { Response } from 'express';
import { ApiTags, ApiOperation, ApiQuery } from '@nestjs/swagger';
import { VoiceService } from './voice.service';

@ApiTags('voice')
@Controller('voice')
export class VoiceController {
  constructor(private readonly voiceService: VoiceService) {}

  @Get('speak')
  @ApiOperation({ summary: 'Synthesize native audio announcement in Amharic, Afaan Oromo, or English' })
  @ApiQuery({ name: 'lang', required: true, enum: ['EN', 'AM', 'OM'], description: 'Language code' })
  @ApiQuery({ name: 'text', required: true, description: 'Text to announce' })
  async speak(
    @Query('lang') lang: string,
    @Query('text') text: string,
    @Res() res: Response,
  ) {
    if (!text || !text.trim()) {
      return res.status(HttpStatus.BAD_REQUEST).json({
        statusCode: HttpStatus.BAD_REQUEST,
        message: 'Query parameter "text" is required',
      });
    }

    try {
      const result = await this.voiceService.synthesize(lang, text);
      res.setHeader('Content-Type', result.contentType);
      res.setHeader('Content-Length', result.buffer.length);
      res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
      res.setHeader('Accept-Ranges', 'bytes');
      return res.send(result.buffer);
    } catch (err: any) {
      return res.status(HttpStatus.INTERNAL_SERVER_ERROR).json({
        statusCode: HttpStatus.INTERNAL_SERVER_ERROR,
        message: 'Failed to synthesize native voice: ' + (err.message || 'Unknown error'),
      });
    }
  }
}
