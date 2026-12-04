import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  Post,
  Query,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiQuery, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { ExpensesService } from './expenses.service';
import { CreateExpenseDto } from './dto/expense.dto';

@ApiTags('expenses')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('expenses')
export class ExpensesController {
  constructor(private readonly expensesService: ExpensesService) {}

  @Post()
  @ApiOperation({ summary: 'Record a driver operating expense (fuel, parking, maintenance, etc.)' })
  async createExpense(
    @CurrentUser('id') driverId: string,
    @Body() dto: CreateExpenseDto,
  ) {
    return this.expensesService.createExpense(driverId, dto);
  }

  @Get()
  @ApiOperation({ summary: 'List driver expenses with date and category filtering' })
  @ApiQuery({ name: 'category', required: false })
  @ApiQuery({ name: 'startDate', required: false })
  @ApiQuery({ name: 'endDate', required: false })
  @ApiQuery({ name: 'fleetId', required: false })
  async getExpenses(
    @CurrentUser('id') driverId: string,
    @Query() query: any,
  ) {
    return this.expensesService.getExpenses(driverId, query);
  }

  @Delete(':id')
  @ApiOperation({ summary: 'Delete an expense record with audit trail' })
  async deleteExpense(
    @Param('id') id: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.expensesService.deleteExpense(id, driverId);
  }
}
