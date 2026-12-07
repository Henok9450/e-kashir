import { Body, Controller, Delete, Get, Param, Post, Query, UseGuards } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { RolesGuard } from '../auth/guards/roles.guard';
import { Roles } from '../auth/decorators/roles.decorator';
import { SmsRuleDto, SmsRulesService } from './sms-rules.service';

@ApiTags('sms-rules')
@Controller('sms-rules')
export class SmsRulesController {
  constructor(private readonly smsRulesService: SmsRulesService) {}

  @Get()
  @ApiOperation({ summary: 'Android app fetches admin-published financial organization & SMS structure rules' })
  async getPublicRules(@Query('sinceMs') sinceMs?: string) {
    return this.smsRulesService.getPublicRules(Number(sinceMs) || 0);
  }

  @Get('admin')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin lists all global financial organization SMS rules' })
  async listAllAdmin() {
    return this.smsRulesService.listAllRulesAdmin();
  }

  @Post('admin')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin publishes or updates a financial organization SMS parsing rule' })
  async upsertRuleAdmin(@Body() body: SmsRuleDto) {
    return this.smsRulesService.upsertRuleAdmin(body);
  }

  @Post('admin/test')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin dry-run tests a rule against a sample SMS before publishing' })
  async testRule(@Body() body: { rule: SmsRuleDto; sampleSender?: string; sampleSms: string }) {
    return this.smsRulesService.testRuleOnSample(body);
  }

  @Delete('admin/:id')
  @UseGuards(JwtAuthGuard, RolesGuard)
  @Roles('ADMIN')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Admin deletes a global SMS rule' })
  async deleteRuleAdmin(@Param('id') id: string) {
    return this.smsRulesService.deleteRuleAdmin(id);
  }
}
