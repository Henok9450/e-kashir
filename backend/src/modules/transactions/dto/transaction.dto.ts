import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import {
  IsArray,
  IsEnum,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsPositive,
  IsString,
  ValidateNested,
} from 'class-validator';
import { Type } from 'class-transformer';

export enum TransactionSourceDto {
  SMS_SHARE = 'SMS_SHARE',
  SMS_MANUAL_PASTE = 'SMS_MANUAL_PASTE',
  MANUAL_ENTRY = 'MANUAL_ENTRY',
}

export class ImportTransactionDto {
  @ApiProperty({
    example:
      'Dear customer, you have received ETB 350.00 from ABEBE BIKILA (0911223344) on 16/11/2026 09:15:30. Transaction number is 5A9B8C7D. Your current balance is ETB 1,250.50. Thank you for using telebirr!',
  })
  @IsNotEmpty()
  @IsString()
  messageText: string;

  @ApiPropertyOptional({ enum: TransactionSourceDto, default: TransactionSourceDto.SMS_SHARE })
  @IsOptional()
  @IsEnum(TransactionSourceDto)
  source?: TransactionSourceDto;
}

export class TripAllocationItemDto {
  @ApiProperty({ example: 'TR-20261116-A1B2' })
  @IsNotEmpty()
  @IsString()
  tripId: string;

  @ApiProperty({ example: 35000, description: 'Amount in ETB cents to allocate to this trip' })
  @IsInt()
  @IsPositive()
  amountCents: number;

  @ApiPropertyOptional({ example: 'Driver confirmed matching passenger' })
  @IsOptional()
  @IsString()
  notes?: string;
}

export class AllocateTransactionDto {
  @ApiProperty({ type: [TripAllocationItemDto] })
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => TripAllocationItemDto)
  allocations: TripAllocationItemDto[];
}

export class ConfirmReconciliationDto {
  @ApiProperty({ example: 'TX-1234' })
  @IsNotEmpty()
  @IsString()
  transactionId: string;

  @ApiProperty({ example: 'TR-20261116-A1B2' })
  @IsNotEmpty()
  @IsString()
  tripId: string;

  @ApiPropertyOptional({ example: 35000, description: 'Optional custom allocation cents' })
  @IsOptional()
  @IsInt()
  @IsPositive()
  allocationCents?: number;

  @ApiPropertyOptional({ example: 'Accepted automated suggestion' })
  @IsOptional()
  @IsString()
  notes?: string;
}
