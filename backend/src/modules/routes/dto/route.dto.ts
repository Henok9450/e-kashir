import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import {
  IsBoolean,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsPositive,
  IsString,
} from 'class-validator';

export class CreateRoutePresetDto {
  @ApiProperty({ example: 'Bole Airport → Megenagna' })
  @IsNotEmpty()
  @IsString()
  name: string;

  @ApiProperty({ example: 'Bole Airport' })
  @IsNotEmpty()
  @IsString()
  startLocation: string;

  @ApiProperty({ example: 'Megenagna' })
  @IsNotEmpty()
  @IsString()
  destination: string;

  @ApiPropertyOptional({ example: 'Bole Medhanealem, Atlas, 22 Mazoria' })
  @IsOptional()
  @IsString()
  intermediateStops?: string;

  @ApiPropertyOptional({ example: 'High density commuter route' })
  @IsOptional()
  @IsString()
  description?: string;

  @ApiPropertyOptional({ example: 15000, description: 'Default fare in ETB cents (e.g. 150.00 ETB = 15000)' })
  @IsOptional()
  @IsInt()
  @IsPositive()
  defaultFareCents?: number;

  @ApiPropertyOptional({ default: false })
  @IsOptional()
  @IsBoolean()
  isFavorite?: boolean;
}

export class UpdateRoutePresetDto {
  @ApiPropertyOptional({ example: 'Bole Airport → Megenagna Express' })
  @IsOptional()
  @IsString()
  name?: string;

  @ApiPropertyOptional({ example: 'Bole Airport Terminal 2' })
  @IsOptional()
  @IsString()
  startLocation?: string;

  @ApiPropertyOptional({ example: 'Megenagna Taxi Station' })
  @IsOptional()
  @IsString()
  destination?: string;

  @ApiPropertyOptional({ example: '22 Mazoria' })
  @IsOptional()
  @IsString()
  intermediateStops?: string;

  @ApiPropertyOptional({ example: 'Express morning service' })
  @IsOptional()
  @IsString()
  description?: string;

  @ApiPropertyOptional({ example: 16000 })
  @IsOptional()
  @IsInt()
  @IsPositive()
  defaultFareCents?: number;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isFavorite?: boolean;

  @ApiPropertyOptional()
  @IsOptional()
  @IsBoolean()
  isActive?: boolean;
}

export class ActivateRouteDto {
  @ApiPropertyOptional({ example: '03-A44556' })
  @IsOptional()
  @IsString()
  vehicleId?: string;

  @ApiPropertyOptional({ example: 'device-android-123' })
  @IsOptional()
  @IsString()
  deviceId?: string;
}
