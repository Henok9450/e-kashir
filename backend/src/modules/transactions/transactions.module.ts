import { Module } from '@nestjs/common';
import { TransactionsController } from './transactions.controller';
import { ReconciliationController } from './reconciliation.controller';
import { TransactionsService } from './transactions.service';
import { SmsParserModule } from '../sms-parser/sms-parser.module';
import { MatchingModule } from '../matching/matching.module';

@Module({
  imports: [SmsParserModule, MatchingModule],
  controllers: [TransactionsController, ReconciliationController],
  providers: [TransactionsService],
  exports: [TransactionsService],
})
export class TransactionsModule {}
