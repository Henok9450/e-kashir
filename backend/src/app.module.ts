import { Module } from '@nestjs/common';
import { AppController } from './app.controller';
import { PrismaModule } from './prisma/prisma.module';
import { AuthModule } from './modules/auth/auth.module';
import { TripsModule } from './modules/trips/trips.module';
import { SmsParserModule } from './modules/sms-parser/sms-parser.module';
import { MatchingModule } from './modules/matching/matching.module';
import { TransactionsModule } from './modules/transactions/transactions.module';
import { ExpensesModule } from './modules/expenses/expenses.module';
import { FleetsModule } from './modules/fleets/fleets.module';
import { ReportsModule } from './modules/reports/reports.module';
import { RoutesModule } from './modules/routes/routes.module';
import { SyncModule } from './modules/sync/sync.module';
import { SubscriptionsModule } from './modules/subscriptions/subscriptions.module';
import { TelegramModule } from './modules/telegram/telegram.module';
import { VoiceModule } from './modules/voice/voice.module';
import { RelayModule } from './modules/relay/relay.module';

@Module({
  imports: [
    PrismaModule,
    AuthModule,
    SubscriptionsModule,
    TelegramModule,
    TripsModule,
    RoutesModule,
    SmsParserModule,
    MatchingModule,
    TransactionsModule,
    ExpensesModule,
    FleetsModule,
    ReportsModule,
    SyncModule,
    VoiceModule,
    RelayModule,
  ],
  controllers: [AppController],
})
export class AppModule {}
