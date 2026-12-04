import { Module } from '@nestjs/common';
import { MatchingEngineService } from './matching.service';

@Module({
  providers: [MatchingEngineService],
  exports: [MatchingEngineService],
})
export class MatchingModule {}
