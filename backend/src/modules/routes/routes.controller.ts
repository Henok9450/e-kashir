import {
  Body,
  Controller,
  Delete,
  Get,
  Param,
  Patch,
  Post,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { JwtAuthGuard } from '../auth/guards/jwt-auth.guard';
import { CurrentUser } from '../auth/decorators/current-user.decorator';
import { RoutesService } from './routes.service';
import { CreateRoutePresetDto, UpdateRoutePresetDto } from './dto/route.dto';

@ApiTags('routes')
@UseGuards(JwtAuthGuard)
@ApiBearerAuth()
@Controller('routes')
export class RoutesController {
  constructor(private readonly routesService: RoutesService) {}

  @Get()
  @ApiOperation({ summary: 'Get all saved route presets with performance metrics for driver' })
  async getRoutes(@CurrentUser('id') driverId: string) {
    return this.routesService.getRoutes(driverId);
  }

  @Get('quick-repeat')
  @ApiOperation({ summary: 'Get the most recently operated route for 1-tap quick trip reactivation' })
  async getQuickRepeat(@CurrentUser('id') driverId: string) {
    return this.routesService.getQuickRepeat(driverId);
  }

  @Get(':id')
  @ApiOperation({ summary: 'Get route preset details and recent journey history' })
  async getRouteById(
    @Param('id') routeId: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.routesService.getRouteById(routeId, driverId);
  }

  @Post()
  @ApiOperation({ summary: 'Create a new predefined route template' })
  async createRoute(
    @CurrentUser('id') driverId: string,
    @Body() dto: CreateRoutePresetDto,
  ) {
    return this.routesService.createRoute(driverId, dto);
  }

  @Patch(':id')
  @ApiOperation({ summary: 'Update an existing route preset' })
  async updateRoute(
    @Param('id') routeId: string,
    @CurrentUser('id') driverId: string,
    @Body() dto: UpdateRoutePresetDto,
  ) {
    return this.routesService.updateRoute(routeId, driverId, dto);
  }

  @Delete(':id')
  @ApiOperation({ summary: 'Delete or deactivate a route preset' })
  async deleteRoute(
    @Param('id') routeId: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.routesService.deleteRoute(routeId, driverId);
  }

  @Post(':id/favorite')
  @ApiOperation({ summary: 'Toggle favorite status for route pin' })
  async toggleFavorite(
    @Param('id') routeId: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.routesService.toggleFavorite(routeId, driverId);
  }

  @Post(':id/duplicate')
  @ApiOperation({ summary: 'Duplicate an existing route preset' })
  async duplicateRoute(
    @Param('id') routeId: string,
    @CurrentUser('id') driverId: string,
  ) {
    return this.routesService.duplicateRoute(routeId, driverId);
  }
}
