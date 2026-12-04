import {
  Body,
  Controller,
  Get,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { MatchingEngineService } from '../matching/matching.service';
import { TransactionsService } from './transactions.service';
import { ConfirmReconciliationDto } from './dto/transaction.dto';

@ApiTags('reconciliation')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('reconciliation')
export class ReconciliationController {
  constructor(
    private readonly matchingService: MatchingEngineService,
    private readonly transactionsService: TransactionsService,
  ) {}

  @Get('suggestions')
  @ApiOperation({
    summary:
      'Get AI/Algorithmic smart reconciliation suggestions for a transaction',
  })
  @ApiQuery({ name: 'transactionId', required: true })
  async getSuggestions(
    @CurrentUser('id') driverId: string,
    @Query('transactionId') transactionId: string,
  ) {
    return this.matchingService.findSuggestionsForTransaction(
      transactionId,
      driverId,
    );
  }

  @Post('confirm')
  @ApiOperation({
    summary:
      'Confirm a reconciliation suggestion and link transaction to trip',
  })
  async confirmMatch(
    @CurrentUser('id') driverId: string,
    @Body() dto: ConfirmReconciliationDto,
  ) {
    // If specific allocationCents not provided, find trip outstanding balance
    const tx = await this.transactionsService.getTransactionById(
      dto.transactionId,
      driverId,
    );

    const allocationAmount =
      dto.allocationCents || tx.financialSummary.unallocatedCents;

    return this.transactionsService.allocateTransaction(
      dto.transactionId,
      driverId,
      {
        allocations: [
          {
            tripId: dto.tripId,
            amountCents: allocationAmount,
            notes: dto.notes || 'Accepted algorithmic matching candidate',
          },
        ],
      },
    );
  }

  @Get('unmatched')
  @ApiOperation({ summary: 'Get all unmatched or unallocated transactions' })
  async getUnmatched(@CurrentUser('id') driverId: string) {
    return this.transactionsService.getTransactions(driverId, {
      unallocatedOnly: true,
    });
  }
}
