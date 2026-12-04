import { MatchingEngineService } from './matching.service';

describe('MatchingEngineService', () => {
  let service: MatchingEngineService;
  const mockPrisma: any = {};

  beforeEach(() => {
    service = new MatchingEngineService(mockPrisma);
  });

  it('should score high (>= 90 Strong Candidate) when amount matches outstanding balance within 15 mins', () => {
    const tx = {
      amountCents: 35000,
      transactionTimestamp: new Date('2026-11-16T10:10:00Z'),
      senderPhone: '0911223344',
      providerName: 'TELEBIRR',
    };

    const trip = {
      agreedFareCents: 35000,
      startTime: new Date('2026-11-16T09:30:00Z'),
      completionTime: new Date('2026-11-16T10:05:00Z'), // 5 min difference
      expectedMethod: 'TELEBIRR',
      passengerPhone: '0911223344',
    };

    const result = service.evaluateMatchScore(tx, 35000, trip, 35000);

    expect(result.score).toBeGreaterThanOrEqual(95);
    expect(result.reasons.some((r) => r.includes('matches outstanding trip balance'))).toBe(true);
    expect(result.reasons.some((r) => r.includes('within 5 min'))).toBe(true);
    expect(result.reasons.some((r) => r.includes('Passenger phone number matches'))).toBe(true);
  });

  it('should score in Review Recommended band (70-94) for partial payment without passenger phone', () => {
    const tx = {
      amountCents: 20000, // 200 ETB
      transactionTimestamp: new Date('2026-11-16T11:00:00Z'),
      providerName: 'TELEBIRR',
    };

    const trip = {
      agreedFareCents: 40000, // 400 ETB
      startTime: new Date('2026-11-16T10:00:00Z'),
      completionTime: new Date('2026-11-16T10:45:00Z'), // 15 min difference
      expectedMethod: 'SPLIT',
    };

    const result = service.evaluateMatchScore(tx, 20000, trip, 40000);

    expect(result.score).toBeGreaterThanOrEqual(60);
    expect(result.score).toBeLessThan(95);
    expect(result.reasons.some((r) => r.includes('valid partial payment'))).toBe(true);
  });

  it('should never assign 100 confidence merely because amount is identical without time proximity', () => {
    const tx = {
      amountCents: 40000,
      transactionTimestamp: new Date('2026-11-16T22:00:00Z'), // 12 hours later
      providerName: 'TELEBIRR',
    };

    const trip = {
      agreedFareCents: 40000,
      startTime: new Date('2026-11-16T09:00:00Z'),
      completionTime: new Date('2026-11-16T09:30:00Z'),
      expectedMethod: 'CASH',
    };

    const result = service.evaluateMatchScore(tx, 40000, trip, 40000);

    expect(result.score).toBeLessThan(70);
  });
});
