import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import {
  IsEnum,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsPositive,
  IsString,
} from 'class-validator';

export enum TripStatusDto {
  DRAFT = 'DRAFT',
  IN_PROGRESS = 'IN_PROGRESS',
  COMPLETED = 'COMPLETED',
  CANCELLED = 'CANCELLED',
}

export enum PaymentMethodDto {
  CASH = 'CASH',
  TELEBIRR = 'TELEBIRR',
  BANK_TRANSFER = 'BANK_TRANSFER',
  OTHER_WALLET = 'OTHER_WALLET',
  SPLIT = 'SPLIT',
}

export enum TripSourceDto {
  INDEPENDENT = 'INDEPENDENT',
  SHARED_MINIBUS = 'SHARED_MINIBUS',
  RIDE = 'RIDE',
  ET_RIDE = 'ET_RIDE',
  FERES = 'FERES',
  FLEET = 'FLEET',
  OTHER = 'OTHER',
}

export class CreateTripDto {
  @ApiProperty({ example: 'Bole Medhanealem' })
  @IsNotEmpty()
  @IsString()
  pickupLocation: string;

  @ApiProperty({ example: 'Piazza / Churchill Ave' })
  @IsNotEmpty()
  @IsString()
  destinationLocation: string;

  @ApiProperty({ example: 40000, description: 'Agreed fare in ETB cents (e.g. 400.00 ETB = 40000)' })
  @IsInt()
  @IsPositive()
  agreedFareCents: number;

  @ApiPropertyOptional({ enum: PaymentMethodDto, default: PaymentMethodDto.CASH })
  @IsOptional()
  @IsEnum(PaymentMethodDto)
  expectedMethod?: PaymentMethodDto;

  @ApiPropertyOptional({ enum: TripSourceDto, default: TripSourceDto.INDEPENDENT })
  @IsOptional()
  @IsEnum(TripSourceDto)
  tripSource?: TripSourceDto;

  @ApiPropertyOptional({ example: 'Alemayehu' })
  @IsOptional()
  @IsString()
  passengerName?: string;

  @ApiPropertyOptional({ example: '0912345678' })
  @IsOptional()
  @IsString()
  passengerPhone?: string;

  @ApiPropertyOptional({ example: '03-A12345' })
  @IsOptional()
  @IsString()
  vehicleId?: string;

  @ApiPropertyOptional({ example: 'Luggage in trunk' })
  @IsOptional()
  @IsString()
  notes?: string;

  @ApiPropertyOptional({ example: 'local-uuid-1234' })
  @IsOptional()
  @IsString()
  offlineLocalId?: string;

  @ApiPropertyOptional({ example: 10000, description: 'Initial cash collected in cents' })
  @IsOptional()
  @IsInt()
  initialCashCollectedCents?: number;

  @ApiPropertyOptional({ enum: TripStatusDto, default: TripStatusDto.COMPLETED })
  @IsOptional()
  @IsEnum(TripStatusDto)
  status?: TripStatusDto;

  @ApiPropertyOptional({ example: 'RT-BOLE-MEGENAGNA' })
  @IsOptional()
  @IsString()
  routePresetId?: string;
}

export class ActivateRouteTripDto {
  @ApiPropertyOptional({ example: '03-A44556' })
  @IsOptional()
  @IsString()
  vehicleId?: string;

  @ApiPropertyOptional({ example: 'device-android-123' })
  @IsOptional()
  @IsString()
  deviceId?: string;
}

export class CloseTripDto {
  @ApiPropertyOptional({ example: 20000, description: 'Cash collected at trip completion in cents' })
  @IsOptional()
  @IsInt()
  cashCollectedCents?: number;

  @ApiPropertyOptional({ example: 'Trip finished at Megenagna terminal' })
  @IsOptional()
  @IsString()
  notes?: string;
}

export class CompleteTripDto {
  @ApiPropertyOptional({ example: 20000, description: 'Cash collected at trip completion in cents' })
  @IsOptional()
  @IsInt()
  cashCollectedCents?: number;

  @ApiPropertyOptional({ enum: PaymentMethodDto })
  @IsOptional()
  @IsEnum(PaymentMethodDto)
  finalPaymentMethod?: PaymentMethodDto;

  @ApiPropertyOptional({ example: 'Passenger requested Telebirr QR' })
  @IsOptional()
  @IsString()
  notes?: string;
}

export class IngestActiveTripSmsDto {
  @ApiProperty({
    example: 'You have received ETB 150.00 from ABEBE BIKILA. Transaction number is 5A9B8C7D.',
    description: 'Raw SMS notification text received during active trip',
  })
  @IsNotEmpty()
  @IsString()
  rawSmsText: string;

  @ApiPropertyOptional({
    example: '2026-11-16T10:36:00.000Z',
    description: 'Android system SMS received timestamp',
  })
  @IsOptional()
  @IsString()
  smsReceivedTime?: string;

  @ApiPropertyOptional({ example: 'device-android-123' })
  @IsOptional()
  @IsString()
  deviceId?: string;
}
