import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import {
  IsEnum,
  IsNotEmpty,
  IsOptional,
  IsString,
  Matches,
  MinLength,
} from 'class-validator';

export enum UserRoleDto {
  INDIVIDUAL_DRIVER = 'INDIVIDUAL_DRIVER',
  FLEET_DRIVER = 'FLEET_DRIVER',
  FLEET_OWNER = 'FLEET_OWNER',
  ADMIN = 'ADMIN',
}

export enum LanguageDto {
  EN = 'EN',
  AM = 'AM',
  OM = 'OM',
}

export enum DriverTypeDto {
  TAXI_DRIVER = 'TAXI_DRIVER',
  MINIBUS_DRIVER = 'MINIBUS_DRIVER',
  HAILING_DRIVER = 'HAILING_DRIVER',
  FLEET_OPERATOR = 'FLEET_OPERATOR',
}

export class CheckPhoneEligibilityDto {
  @ApiProperty({
    example: '0911223344',
    description: 'Driver Ethiopian phone number (09... or 07...)',
  })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;
}

export class SendOtpDto {
  @ApiProperty({
    example: '0911223344',
    description: 'Ethiopian phone number in any standard format (09..., 07..., +251...)',
  })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiPropertyOptional({
    enum: ['REGISTRATION', 'LOGIN', 'PHONE_CHANGE'],
    default: 'REGISTRATION',
  })
  @IsOptional()
  @IsString()
  purpose?: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE';
}

export class VerifyOtpDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456', description: '6-digit OTP code' })
  @IsNotEmpty()
  @IsString()
  otpCode: string;

  @ApiPropertyOptional({
    enum: ['REGISTRATION', 'LOGIN', 'PHONE_CHANGE'],
    default: 'REGISTRATION',
  })
  @IsOptional()
  @IsString()
  purpose?: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE';
}

export class RegisterUserDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456', description: 'Verified 6-digit OTP code' })
  @IsNotEmpty()
  @IsString()
  otpCode: string;

  @ApiProperty({ example: 'Kassahun Tadesse', description: 'Full legal driver name' })
  @IsNotEmpty()
  @IsString()
  fullName: string;

  @ApiPropertyOptional({ example: '123456', description: '6-digit security PIN' })
  @IsOptional()
  @IsString()
  @Matches(/^\d{6}$/, { message: 'PIN must be exactly 6 digits' })
  pin?: string;

  @ApiPropertyOptional({ example: 'Password123!', minLength: 6 })
  @IsOptional()
  @IsString()
  @MinLength(6)
  password?: string;

  @ApiPropertyOptional({ enum: LanguageDto, default: LanguageDto.EN })
  @IsOptional()
  @IsEnum(LanguageDto)
  preferredLanguage?: LanguageDto;

  @ApiPropertyOptional({ enum: DriverTypeDto, default: DriverTypeDto.TAXI_DRIVER })
  @IsOptional()
  @IsString()
  driverType?: string;

  @ApiPropertyOptional({ example: 'free-trial', default: 'free-trial' })
  @IsOptional()
  @IsString()
  selectedPlanId?: string;

  @ApiPropertyOptional({ example: '03-A99881', description: 'Vehicle plate number' })
  @IsOptional()
  @IsString()
  vehicleRegistrationNumber?: string;
}

export class LoginWithOtpDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456' })
  @IsNotEmpty()
  @IsString()
  otpCode: string;
}

export class LoginWithPinDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456', description: '6-digit security PIN' })
  @IsNotEmpty()
  @IsString()
  @Matches(/^\d{6}$/, { message: 'Security PIN must be exactly 6 digits' })
  pin: string;
}

export class ForgotPinRequestDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;
}

export class VerifyPinResetOtpDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456', description: '6-digit OTP code received in Telegram' })
  @IsNotEmpty()
  @IsString()
  otpCode: string;
}

export class ResetPinDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: 'uuid-reset-token', description: 'Single-use reset authorization token' })
  @IsOptional()
  @IsString()
  resetToken?: string;

  @ApiProperty({ example: 'uuid-reset-token', description: 'Single-use reset authorization token' })
  @IsOptional()
  @IsString()
  pinResetToken?: string;

  @ApiProperty({ example: '654321', description: 'New 6-digit security PIN' })
  @IsNotEmpty()
  @IsString()
  @Matches(/^\d{6}$/, { message: 'New PIN must be exactly 6 digits' })
  newPin: string;
}


export class LoginDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: 'Password123!' })
  @IsNotEmpty()
  @IsString()
  password: string;
}

export class UpdateProfileDto {
  @ApiPropertyOptional({ example: 'Kassahun Tadesse' })
  @IsOptional()
  @IsString()
  fullName?: string;

  @ApiPropertyOptional({ enum: LanguageDto })
  @IsOptional()
  @IsEnum(LanguageDto)
  preferredLanguage?: LanguageDto;

  @ApiPropertyOptional({ enum: DriverTypeDto })
  @IsOptional()
  @IsString()
  driverType?: string;

  @ApiPropertyOptional()
  @IsOptional()
  @IsString()
  profilePictureUrl?: string;
}

export class ChangePhoneRequestDto {
  @ApiProperty({ example: '0922334455', description: 'New Ethiopian phone number' })
  @IsNotEmpty()
  @IsString()
  newPhoneNumber: string;
}

export class ChangePhoneVerifyDto {
  @ApiProperty({ example: '0922334455' })
  @IsNotEmpty()
  @IsString()
  newPhoneNumber: string;

  @ApiProperty({ example: '123456' })
  @IsNotEmpty()
  @IsString()
  otpCode: string;
}


