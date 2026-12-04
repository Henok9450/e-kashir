import { Injectable, NotFoundException } from '@nestjs/common';
import { PrismaService } from '../../prisma/prisma.service';
import { CreateExpenseDto } from './dto/expense.dto';

@Injectable()
export class ExpensesService {
  constructor(private readonly prisma: PrismaService) {}

  async createExpense(driverId: string, dto: CreateExpenseDto) {
    const expense = await this.prisma.expense.create({
      data: {
        driverId,
        vehicleId: dto.vehicleId,
        category: dto.category as any,
        amountCents: dto.amountCents,
        paymentMethod: (dto.paymentMethod as any) || 'CASH',
        notes: dto.notes,
        receiptUrl: dto.receiptUrl,
      },
    });

    // Audit log
    await this.prisma.auditLog.create({
      data: {
        entityName: 'Expense',
        entityId: expense.id,
        action: 'CREATE',
        performedById: driverId,
        newState: JSON.stringify(expense),
      },
    });

    return this.enrichExpense(expense);
  }

  async getExpenses(
    driverId: string,
    query: {
      category?: string;
      startDate?: string;
      endDate?: string;
      fleetId?: string;
    },
  ) {
    const where: any = {};
    if (query.fleetId) {
      where.fleetId = query.fleetId;
    } else {
      where.driverId = driverId;
    }

    if (query.category) where.category = query.category;
    if (query.startDate || query.endDate) {
      where.expenseDate = {};
      if (query.startDate) where.expenseDate.gte = new Date(query.startDate);
      if (query.endDate) where.expenseDate.lte = new Date(query.endDate);
    }

    const expenses = await this.prisma.expense.findMany({
      where,
      orderBy: { expenseDate: 'desc' },
    });

    return expenses.map((e) => this.enrichExpense(e));
  }

  async deleteExpense(id: string, driverId: string) {
    const expense = await this.prisma.expense.findUnique({ where: { id } });
    if (!expense || expense.driverId !== driverId) {
      throw new NotFoundException(`Expense ${id} not found`);
    }

    await this.prisma.expense.delete({ where: { id } });

    await this.prisma.auditLog.create({
      data: {
        entityName: 'Expense',
        entityId: id,
        action: 'DELETE',
        performedById: driverId,
        previousState: JSON.stringify(expense),
      },
    });

    return { message: 'Expense deleted successfully' };
  }

  private enrichExpense(e: any) {
    return {
      ...e,
      amountETB: (e.amountCents / 100).toFixed(2),
    };
  }
}
