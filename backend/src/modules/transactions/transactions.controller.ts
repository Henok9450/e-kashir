import {
  Body,
  Controller,
  Get,
  Param,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { TransactionsService } from './transactions.service';
import {
  AllocateTransactionDto,
  ImportTransactionDto,
} from './dto/transaction.dto';

@ApiTags('transactions')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('transactions')
export class TransactionsController {
  constructor(private readonly transactionsService: TransactionsService) {}

  @Post('import')
  @ApiOperation({ summary: 'Import financial SMS text via share intent or manual paste' })
  async importSms(
    @CurrentUser('id') driverId: string,
    @Body() dto: ImportTransactionDto,
  ) {
    return this.transactionsService.importSms(driverId, dto);
  }

  @Get()
  @ApiOperation({ summary: 'List transactions with filtering by status and provider' })
  @ApiQuery({ name: 'providerName', required: false })
  @ApiQuery({ name: 'verificationStatus', required: false })
  @ApiQuery({ name: 'unallocatedOnly', required: false, type: Boolean })
  async getTransactions(
    @CurrentUser('id') driverId: string,
    @Query() query: any,
  ) {
    return this.transactionsService.getTransactions(driverId, query);
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get transaction details and all linked trip allocations' })
  async getTransactionById(
    @Param('id') id: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.transactionsService.getTransactionById(id, driverId);
  }

  @Post(':id/allocate')
  @ApiOperation({ summary: 'Allocate transaction amount to one or more trips' })
  async allocateTransaction(
    @Param('id') id: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: AllocateTransactionDto,
  ) {
    return this.transactionsService.allocateTransaction(id, driverId, dto);
  }
}
