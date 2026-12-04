import { TripsService } from './trips.service';
import { SmsParserService } from '../sms-parser/sms-parser.service';
import { BadRequestException } from '@nestjs/common';

describe('Shared Taxi Route Presets, Active Journeys & Automatic Telebirr Collection', () => {
  let service: TripsService;
  let smsParser: SmsParserService;
  let mockPrisma: any;

  beforeEach(() => {
    smsParser = new SmsParserService();
    mockPrisma = {
      trip: {
        findFirst: jest.fn(),
        findUnique: jest.fn(),
        create: jest.fn(),
        update: jest.fn(),
      },
      routePreset: {
        findFirst: jest.fn(),
        update: jest.fn(),
      },
      smsMonitoringSession: {
        findFirst: jest.fn(),
        create: jest.fn(),
        updateMany: jest.fn(),
      },
      transaction: {
        findFirst: jest.fn(),
        create: jest.fn(),
        update: jest.fn(),
      },
      tripTransactionCandidate: {
        findFirst: jest.fn(),
        create: jest.fn(),
      },
      paymentAllocation: {
        create: jest.fn(),
      },
      auditLog: {
        create: jest.fn(),
      },
      vehicle: {
        findFirst: jest.fn(),
      },
    };
    service = new TripsService(mockPrisma, smsParser);
  });

  describe('One-Active-Trip Rule', () => {
    it('should prevent driver from activating a new trip if one is already active', async () => {
      mockPrisma.trip.findFirst.mockResolvedValue({
        id: 'TR-ACTIVE-01',
        status: 'IN_PROGRESS',
        routeName: 'Bole Airport → Megenagna',
      });

      await expect(
        service.activateRouteTrip('driver-1', 'RT-001', {}),
      ).rejects.toThrow('You already have an active trip. Please close the current trip before starting another journey.');
    });

    it('should permit activation when no trip is currently in progress', async () => {
      mockPrisma.trip.findFirst.mockResolvedValueOnce(null); // No active trip
      mockPrisma.routePreset.findFirst.mockResolvedValueOnce({
        id: 'RT-001',
        driverId: 'driver-1',
        name: 'Bole Airport → Megenagna',
        startLocation: 'Bole Airport',
        destination: 'Megenagna',
        intermediateStops: '22 Mazoria',
        defaultFareCents: 15000,
      });

      const mockCreatedTrip = {
        id: 'TR-20261116-A1B2',
        driverId: 'driver-1',
        routeName: 'Bole Airport → Megenagna',
        pickupLocation: 'Bole Airport',
        destinationLocation: 'Megenagna',
        agreedFareCents: 15000,
        status: 'IN_PROGRESS',
        telebirrCollectionCents: 0,
        telebirrTransactionCount: 0,
        startTime: new Date(),
        cashCollections: [],
        paymentAllocations: [],
      };

      mockPrisma.trip.create.mockResolvedValueOnce(mockCreatedTrip);
      mockPrisma.routePreset.update.mockResolvedValueOnce({});
      mockPrisma.smsMonitoringSession.create.mockResolvedValueOnce({ id: 'SESS-001' });

      const result = await service.activateRouteTrip('driver-1', 'RT-001', {});
      expect(result.trip.id).toBeDefined();
      expect(result.trip.status).toBe('IN_PROGRESS');
      expect(mockPrisma.routePreset.update).toHaveBeenCalledWith(
        expect.objectContaining({
          where: { id: 'RT-001' },
          data: { tripsCount: { increment: 1 }, lastUsedAt: expect.any(Date) },
        }),
      );
    });
  });

  describe('Automatic Telebirr Ingestion & Multi-Passenger Collection', () => {
    it('should automatically register an eligible incoming Telebirr payment without manual confirmation', async () => {
      const tripStartTime = new Date(Date.now() - 10 * 60 * 1000); // Started 10 min ago
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-00125',
        driverId: 'driver-1',
        status: 'IN_PROGRESS',
        startTime: tripStartTime,
        telebirrCollectionCents: 0,
        telebirrTransactionCount: 0,
        cashCollections: [],
        paymentAllocations: [],
        monitoringSessions: [{ id: 'SESS-100', status: 'ACTIVE', candidates: [] }],
      });

      mockPrisma.smsMonitoringSession.findFirst.mockResolvedValueOnce({
        id: 'SESS-100',
        tripId: 'TR-00125',
        driverId: 'driver-1',
        status: 'ACTIVE',
      });

      mockPrisma.transaction.findFirst.mockResolvedValueOnce(null); // Not duplicate
      mockPrisma.transaction.create.mockResolvedValueOnce({
        id: 'TX-1001',
        amountCents: 15000,
      });

      mockPrisma.tripTransactionCandidate.create.mockResolvedValueOnce({
        id: 'CAND-1',
        status: 'AUTOMATICALLY_REGISTERED',
        isAutoRegistered: true,
      });

      mockPrisma.trip.update.mockResolvedValueOnce({
        id: 'TR-00125',
        telebirrCollectionCents: 15000,
        telebirrTransactionCount: 1,
      });

      // Mock getLiveMonitoringPanel findUnique
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-00125',
        status: 'IN_PROGRESS',
        startTime: tripStartTime,
        telebirrCollectionCents: 15000,
        telebirrTransactionCount: 1,
        cashCollections: [],
        paymentAllocations: [{ allocatedCents: 15000, status: 'CONFIRMED' }],
        monitoringSessions: [{ candidates: [] }],
      });

      const smsText = 'You have received ETB 150.00 from ABEBE BIKILA (0911223344) on 16/11/2026 10:35:00. Transaction number is 5A9B8C7D.';
      const result = await service.ingestActiveTripSms('TR-00125', 'driver-1', {
        rawSmsText: smsText,
      });

      expect(result.accepted).toBe(true);
      expect(result.automaticallyRegistered).toBe(true);
      expect(result.registrationStatus).toBe('AUTOMATICALLY_REGISTERED');
      expect(result.amountCents).toBe(15000);
      expect(result.amountETB).toBe('150.00');

      // Verify payment allocation was created automatically with AUTOMATICALLY_REGISTERED
      expect(mockPrisma.paymentAllocation.create).toHaveBeenCalledWith(
        expect.objectContaining({
          data: expect.objectContaining({
            tripId: 'TR-00125',
            allocatedCents: 15000,
            allocationType: 'AUTOMATICALLY_REGISTERED',
            isAutoRegistered: true,
          }),
        }),
      );
    });

    it('should ignore outgoing SMS and not increment collections', async () => {
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-00125',
        driverId: 'driver-1',
        status: 'IN_PROGRESS',
        startTime: new Date(),
      });

      const outgoingSms = 'You have transferred ETB 300.00 to TOTAL GAS STATION. Txn Id: OUT998811.';
      const result = await service.ingestActiveTripSms('TR-00125', 'driver-1', {
        rawSmsText: outgoingSms,
      });

      expect(result.accepted).toBe(false);
      expect(result.automaticallyRegistered).toBe(false);
      expect(result.registrationStatus).toBe('OUTGOING');
      expect(mockPrisma.paymentAllocation.create).not.toHaveBeenCalled();
    });

    it('should detect duplicate transaction references and ignore them without double crediting', async () => {
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-00125',
        driverId: 'driver-1',
        status: 'IN_PROGRESS',
        startTime: new Date(),
      });

      mockPrisma.smsMonitoringSession.findFirst.mockResolvedValueOnce({ id: 'SESS-100' });

      // Transaction already exists
      mockPrisma.transaction.findFirst.mockResolvedValueOnce({
        id: 'TX-EXISTING',
        providerTransactionRef: '5A9B8C7D',
      });

      const smsText = 'You have received ETB 150.00 from ABEBE on 16/11/2026 10:35:00. Transaction number is 5A9B8C7D.';
      const result = await service.ingestActiveTripSms('TR-00125', 'driver-1', {
        rawSmsText: smsText,
      });

      expect(result.accepted).toBe(false);
      expect(result.automaticallyRegistered).toBe(false);
      expect(result.registrationStatus).toBe('DUPLICATE');
      expect(mockPrisma.paymentAllocation.create).not.toHaveBeenCalled();
    });
  });

  describe('Consecutive Trip Isolation & Late-Arriving SMS Grace', () => {
    it('should associate late-arriving SMS with earlier completed trip based on provider event timestamp', async () => {
      const trip1Start = new Date(Date.now() - 40 * 60 * 1000); // 40m ago
      const trip1End = new Date(Date.now() - 20 * 60 * 1000); // 20m ago
      const eventTime = new Date(Date.now() - 25 * 60 * 1000); // occurred 25m ago (during trip 1!)

      // Trip 2 is currently active (started 15m ago)
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-002',
        driverId: 'driver-1',
        status: 'IN_PROGRESS',
        startTime: new Date(Date.now() - 15 * 60 * 1000), // Started 15m ago
      });

      mockPrisma.smsMonitoringSession.findFirst.mockResolvedValueOnce({ id: 'SESS-200' });
      mockPrisma.transaction.findFirst.mockResolvedValueOnce(null);

      // Finds earlier trip TR-001 that covers eventTime
      mockPrisma.trip.findFirst.mockResolvedValueOnce({
        id: 'TR-001',
        driverId: 'driver-1',
        status: 'COMPLETED',
        startTime: trip1Start,
        completionTime: trip1End,
      });

      mockPrisma.transaction.create.mockResolvedValueOnce({ id: 'TX-LATE', amountCents: 15000 });
      mockPrisma.tripTransactionCandidate.create.mockResolvedValueOnce({});
      mockPrisma.trip.update.mockResolvedValueOnce({ id: 'TR-001' });

      // Live panel mock
      mockPrisma.trip.findUnique.mockResolvedValueOnce({
        id: 'TR-001',
        status: 'COMPLETED',
        startTime: trip1Start,
        telebirrCollectionCents: 15000,
        telebirrTransactionCount: 1,
        cashCollections: [],
        paymentAllocations: [],
        monitoringSessions: [],
      });

      const timeStr = eventTime.toISOString();
      const rawText = `You have received ETB 150.00 from PASSENGER on ${eventTime.toLocaleDateString('en-GB')} ${eventTime.toLocaleTimeString('en-GB')}. Transaction number is LATE12345.`;

      const result = await service.ingestActiveTripSms('TR-002', 'driver-1', {
        rawSmsText: rawText,
        smsReceivedTime: new Date().toISOString(),
      });

      expect(result.targetTripId).toBe('TR-001');
      expect(mockPrisma.paymentAllocation.create).toHaveBeenCalledWith(
        expect.objectContaining({
          data: expect.objectContaining({
            tripId: 'TR-001',
          }),
        }),
      );
    });
  });
});
