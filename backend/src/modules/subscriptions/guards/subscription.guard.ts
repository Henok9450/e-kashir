import {
  CanActivate,
  ExecutionContext,
  ForbiddenException,
  Injectable,
} from '@nestjs/common';
import { PrismaService } from '../../../prisma/prisma.service';

@Injectable()
export class SubscriptionGuard implements CanActivate {
  constructor(private readonly prisma: PrismaService) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const request = context.switchToHttp().getRequest();
    const user = request.user;

    if (!user || !user.id) {
      return false;
    }

    // Admins bypass subscription check
    if (user.role === 'ADMIN') {
      return true;
    }

    const sub = await this.prisma.userSubscription.findFirst({
      where: { userId: user.id },
      orderBy: { createdAt: 'desc' },
    });

    if (!sub) {
      throw new ForbiddenException({
        statusCode: 403,
        error: 'SUBSCRIPTION_REQUIRED',
        message:
          'No active RideLedger subscription found. Please select a plan to synchronize cloud records.',
      });
    }

    const now = new Date();
    const isEntitled =
      (sub.status === 'ACTIVE' ||
        sub.status === 'TRIAL' ||
        sub.status === 'GRACE_PERIOD') &&
      sub.expiryDate > now;

    if (!isEntitled) {
      throw new ForbiddenException({
        statusCode: 403,
        error: 'SUBSCRIPTION_EXPIRED',
        message:
          'Your RideLedger subscription has expired. Please renew to continue synchronizing new cloud data.',
        expiryDate: sub.expiryDate,
        status: sub.status,
      });
    }

    return true;
  }
}
