import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsBoolean, IsInt, IsNotEmpty, IsOptional, IsString } from 'class-validator';

export class SelectPlanDto {
  @ApiProperty({ example: 'monthly-pro', description: 'ID of the subscription plan' })
  @IsNotEmpty()
  @IsString()
  planId: string;
}

export class SubmitSubscriptionPaymentDto {
  @ApiProperty({ example: 'monthly-pro' })
  @IsNotEmpty()
  @IsString()
  planId: string;

  @ApiProperty({ example: 'TELEBIRR', default: 'TELEBIRR' })
  @IsNotEmpty()
  @IsString()
  provider: string;

  @ApiProperty({
    example: 'TB-SUB-998811',
    description: 'Unique Telebirr or CBE Birr transaction reference for subscription fee',
  })
  @IsNotEmpty()
  @IsString()
  providerReference: string;

  @ApiProperty({ example: 29900, description: 'Amount in ETB cents (e.g. 299.00 ETB = 29900)' })
  @IsInt()
  amountCents: number;

  @ApiPropertyOptional({ example: 'Monthly subscription payment via Telebirr' })
  @IsOptional()
  @IsString()
  notes?: string;
}

export class VerifySubscriptionPaymentDto {
  @ApiProperty({ description: 'ID of the subscription payment record' })
  @IsNotEmpty()
  @IsString()
  paymentId: string;

  @ApiProperty({ example: true, description: 'Whether to approve or reject the payment' })
  @IsBoolean()
  approve: boolean;

  @ApiPropertyOptional({ example: 'Verified with Telebirr merchant portal batch 404' })
  @IsOptional()
  @IsString()
  verificationNotes?: string;
}

export class CreatePaymentOrderDto {
  @ApiProperty({ example: 'monthly-pro' })
  @IsNotEmpty()
  @IsString()
  planId: string;

  @ApiPropertyOptional({ example: 'TELEBIRR', default: 'TELEBIRR' })
  @IsOptional()
  @IsString()
  paymentMethod?: string;

  @ApiPropertyOptional({ example: 'Order for monthly pro subscription' })
  @IsOptional()
  @IsString()
  customerNotes?: string;
}

export class AdminApprovePaymentOrderDto {
  @ApiProperty({
    example: 'TB-98234129',
    description: 'Unique Telebirr or bank reference confirmed received in official account',
  })
  @IsNotEmpty()
  @IsString()
  transactionReference: string;

  @ApiPropertyOptional({ example: 30000, description: 'Verified amount in cents' })
  @IsOptional()
  @IsInt()
  verifiedAmountCents?: number;

  @ApiPropertyOptional({ example: 'Confirmed against Ethio Telecom merchant statement' })
  @IsOptional()
  @IsString()
  adminNotes?: string;
}

export class AdminRejectPaymentOrderDto {
  @ApiProperty({
    example: 'Transaction reference not found on merchant portal statement',
    description: 'Reason for rejecting payment',
  })
  @IsNotEmpty()
  @IsString()
  rejectionReason: string;

  @ApiPropertyOptional({ example: 'Screenshot blurry or invalid' })
  @IsOptional()
  @IsString()
  adminNotes?: string;
}

