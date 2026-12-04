import { IsArray, IsBoolean, IsInt, IsOptional, IsString, ValidateNested } from 'class-validator';
import { Type } from 'class-transformer';
import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';

export class SyncPaymentItemDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  clientLocalId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  client_local_id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  tripBusinessId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  trip_business_id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  routeName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  route_name?: string;

  @ApiPropertyOptional({ default: 'TELEBIRR' })
  @IsOptional()
  @IsString()
  provider?: string;

  @ApiPropertyOptional({ description: 'Amount in ETB cents (e.g. 15000 = 150.00 ETB)' })
  @IsOptional()
  @IsInt()
  amountCents?: number;

  @ApiPropertyOptional({ description: 'Amount in ETB cents (snake_case alias)' })
  @IsOptional()
  @IsInt()
  amount_cents?: number;

  @ApiPropertyOptional({ description: 'Unique transaction reference (e.g. TB992818)' })
  @IsOptional()
  @IsString()
  reference?: string;

  @ApiPropertyOptional({ description: 'Unique transaction reference alias' })
  @IsOptional()
  @IsString()
  provider_transaction_ref?: string;

  @ApiPropertyOptional({ description: 'Provider event timestamp (ISO 8601)' })
  @IsOptional()
  @IsString()
  eventTimestamp?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  event_timestamp?: string;

  @ApiPropertyOptional({ description: 'SMS reception timestamp (ISO 8601)' })
  @IsOptional()
  @IsString()
  smsReceivedTimestamp?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  sms_received_timestamp?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  timeStr?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  time_str?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  payerName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  payer_name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  payerPhone?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  payer_phone?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  rawSms?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  raw_sms?: string;

  @ApiPropertyOptional({ default: 'CONFIRMED' })
  @IsOptional()
  @IsString()
  status?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isAutoRegistered?: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  is_auto?: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  reversalTargetRef?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  reversal_target_ref?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  user_phone?: string;
}

export class SyncTripItemDto {
  @ApiPropertyOptional({ description: 'Trip ID' })
  @IsOptional()
  @IsString()
  tripId?: string;

  @ApiPropertyOptional({ description: 'Trip ID' })
  @IsOptional()
  @IsString()
  id?: string;

  @ApiPropertyOptional({ description: 'Business trip ID (e.g. TR-20261119-4B55)' })
  @IsOptional()
  @IsString()
  tripBusinessId?: string;

  @ApiPropertyOptional({ description: 'Business trip ID (snake_case alias)' })
  @IsOptional()
  @IsString()
  trip_business_id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  routeName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  route_name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  startTime?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  start_time?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  endTime?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  end_time?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  durationMins?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  duration_mins?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  telebirrCents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  telebirr_cents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  cashCents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  cash_cents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  passengerCount?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  passenger_count?: number;

  @ApiPropertyOptional({ default: 'COMPLETED' })
  @IsOptional()
  @IsString()
  status?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  user_phone?: string;
}

export class SyncCashItemDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  clientLocalId?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  client_local_id?: string;

  @ApiPropertyOptional({ description: 'Associated trip business ID' })
  @IsOptional()
  @IsString()
  tripBusinessId?: string;

  @ApiPropertyOptional({ description: 'Associated trip business ID (snake_case)' })
  @IsOptional()
  @IsString()
  trip_business_id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  routeName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  route_name?: string;

  @ApiPropertyOptional({ description: 'Cash collected in ETB cents' })
  @IsOptional()
  @IsInt()
  amountCents?: number;

  @ApiPropertyOptional({ description: 'Cash collected in ETB cents (snake_case)' })
  @IsOptional()
  @IsInt()
  amount_cents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  passengerCount?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  passenger_count?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  collectedAt?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  collected_at?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  notes?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  user_phone?: string;
}

export class SyncRoutePresetItemDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  name?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  startLocation?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  destination?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  intermediateStops?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  defaultFareCents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isFavorite?: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  tripsCount?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isActive?: boolean;
}

export class SyncExpenseItemDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  id?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  category?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsInt()
  amountCents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  paymentMethod?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  notes?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  expenseDate?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isDeleted?: boolean;
}

export class SyncProfileDto {
  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  fullName?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  preferredLanguage?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  vehiclePlate?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  vehicleModel?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  licenseNumber?: string;
}

export class SyncPushDto {
  @ApiPropertyOptional({ type: [SyncPaymentItemDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => SyncPaymentItemDto)
  payments?: SyncPaymentItemDto[];

  @ApiPropertyOptional({ type: [SyncTripItemDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => SyncTripItemDto)
  trips?: SyncTripItemDto[];

  @ApiPropertyOptional({ type: [SyncCashItemDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => SyncCashItemDto)
  cashCollections?: SyncCashItemDto[];

  @ApiPropertyOptional({ type: [SyncRoutePresetItemDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => SyncRoutePresetItemDto)
  routePresets?: SyncRoutePresetItemDto[];

  @ApiPropertyOptional({ type: [SyncExpenseItemDto] })
  @IsOptional()
  @IsArray()
  @ValidateNested({ each: true })
  @Type(() => SyncExpenseItemDto)
  expenses?: SyncExpenseItemDto[];

  @ApiPropertyOptional({ type: SyncProfileDto })
  @IsOptional()
  @ValidateNested()
  @Type(() => SyncProfileDto)
  profile?: SyncProfileDto;
}
