import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { IsNotEmpty, IsOptional, IsString } from 'class-validator';

export interface TelegramUser {
  id: number;
  is_bot: boolean;
  first_name: string;
  last_name?: string;
  username?: string;
  language_code?: string;
}

export interface TelegramChat {
  id: number;
  first_name?: string;
  last_name?: string;
  username?: string;
  type: string; // "private", "group", etc.
}

export interface TelegramContact {
  phone_number: string;
  first_name: string;
  last_name?: string;
  user_id?: number;
  vcard?: string;
}

export interface TelegramPhotoSize {
  file_id: string;
  file_unique_id: string;
  width: number;
  height: number;
  file_size?: number;
}

export interface TelegramMessage {
  message_id: number;
  from?: TelegramUser;
  chat: TelegramChat;
  date: number;
  text?: string;
  contact?: TelegramContact;
  photo?: TelegramPhotoSize[];
  caption?: string;
}

export interface TelegramUpdate {
  update_id: number;
  message?: TelegramMessage;
  callback_query?: any;
}

export class RequestLinkDto {
  @ApiProperty({ example: '0911223344', description: 'Ethiopian mobile phone number' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiPropertyOptional({ example: 'REGISTRATION', default: 'REGISTRATION' })
  @IsOptional()
  @IsString()
  purpose?: 'REGISTRATION' | 'ACCOUNT_LINK';
}

export class VerifyTelegramOtpDto {
  @ApiProperty({ example: '0911223344' })
  @IsNotEmpty()
  @IsString()
  phoneNumber: string;

  @ApiProperty({ example: '123456' })
  @IsNotEmpty()
  @IsString()
  otp: string;

  @ApiPropertyOptional({ example: 'REGISTRATION' })
  @IsOptional()
  @IsString()
  purpose?: 'REGISTRATION' | 'LOGIN' | 'PHONE_CHANGE';
}
