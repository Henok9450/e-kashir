import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsEnum, IsInt, IsNotEmpty, IsOptional, IsPositive, IsString } from 'class-validator';

export enum ExpenseCategoryDto {
  FUEL = 'FUEL',
  PARKING = 'PARKING',
  MAINTENANCE = 'MAINTENANCE',
  CAR_WASH = 'CAR_WASH',
  VEHICLE_RENTAL = 'VEHICLE_RENTAL',
  PLATFORM_COMMISSION = 'PLATFORM_COMMISSION',
  OTHER = 'OTHER',
}

export enum ExpensePaymentMethodDto {
  CASH = 'CASH',
  TELEBIRR = 'TELEBIRR',
  BANK_TRANSFER = 'BANK_TRANSFER',
}

export class CreateExpenseDto {
  @ApiProperty({ enum: ExpenseCategoryDto, example: ExpenseCategoryDto.FUEL })
  @IsEnum(ExpenseCategoryDto)
  category: ExpenseCategoryDto;

  @ApiProperty({ example: 120000, description: 'Expense amount in ETB cents (e.g. 1,200.00 ETB = 120000)' })
  @IsInt()
  @IsPositive()
  amountCents: number;

  @ApiPropertyOptional({ enum: ExpensePaymentMethodDto, default: ExpensePaymentMethodDto.CASH })
  @IsOptional()
  @IsEnum(ExpensePaymentMethodDto)
  paymentMethod?: ExpensePaymentMethodDto;

  @ApiPropertyOptional({ example: 'Total Bole fuel station 15 liters' })
  @IsOptional()
  @IsString()
  notes?: string;

  @ApiPropertyOptional({ example: 'https://example.com/receipt.jpg' })
  @IsOptional()
  @IsString()
  receiptUrl?: string;

  @ApiPropertyOptional({ example: '03-A12345' })
  @IsOptional()
  @IsString()
  vehicleId?: string;
}
