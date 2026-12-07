import { Module } from '@nestjs/common';
import { SmsParserService } from './sms-parser.service';
import { SmsRulesService } from './sms-rules.service';
import { SmsRulesController } from './sms-rules.controller';

@Module({
  controllers: [SmsRulesController],
  providers: [SmsParserService, SmsRulesService],
  exports: [SmsParserService, SmsRulesService],
})
export class SmsParserModule {}
