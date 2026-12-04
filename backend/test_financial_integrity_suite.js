require('dotenv').config();
const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();
const jwt = require('jsonwebtoken');

const BASE_URL = 'http://localhost:4000/api/v1';

async function runSuite() {
  console.log('=====================================================');
  console.log('RIDELEDGER FINANCIAL DATA INTEGRITY VERIFICATION SUITE');
  console.log('=====================================================\n');

  let passed = 0;
  let failed = 0;

  function assert(condition, testName, details) {
    if (condition) {
      console.log(`✅ PASS: ${testName}`);
      passed++;
    } else {
      console.error(`❌ FAIL: ${testName} - ${details || ''}`);
      failed++;
    }
  }

  try {
    // 1. Locate Gashaw Sultan in Supabase
    const gashaw = await prisma.user.findFirst({
      where: {
        OR: [
          { phoneNumber: '+251934526580' },
          { fullName: { contains: 'Gashaw', mode: 'insensitive' } }
        ]
      },
      include: { subscriptions: true }
    });

    assert(!!gashaw, 'Gashaw Sultan account exists in Supabase', JSON.stringify(gashaw ? gashaw.id : null));
    console.log(`Driver ID: ${gashaw.id}, Phone: ${gashaw.phoneNumber}`);

    // Generate JWT token for Gashaw
    const token = jwt.sign(
      { sub: gashaw.id, id: gashaw.id, phoneNumber: gashaw.phoneNumber, role: gashaw.role },
      process.env.JWT_SECRET || 'rideledger-super-secure-production-ready-jwt-key-et-2026',
      { expiresIn: '7d' }
    );

    // 2. Test Sync Push with the two completed trips (ETB 900.00 each = 90,000 cents each)
    const trip1Id = 'TR-20261120-1216';
    const trip2Id = 'TR-20261120-1217';
    const route = 'AYAT ADEBABAY → MEXICO';

    const syncPayload = {
      trips: [
        {
          tripBusinessId: trip1Id,
          trip_business_id: trip1Id,
          routeName: route,
          route_name: route,
          startTime: '2026-11-20T09:15:00.000Z',
          endTime: '2026-11-20T09:16:00.000Z',
          durationMins: 1,
          duration_mins: 1,
          telebirrCents: 90000,
          telebirr_cents: 90000,
          cashCents: 0,
          cash_cents: 0,
          passengerCount: 6,
          passenger_count: 6,
          status: 'COMPLETED'
        },
        {
          tripBusinessId: trip2Id,
          trip_business_id: trip2Id,
          routeName: route,
          route_name: route,
          startTime: '2026-11-20T09:16:30.000Z',
          endTime: '2026-11-20T09:17:30.000Z',
          durationMins: 1,
          duration_mins: 1,
          telebirrCents: 90000,
          telebirr_cents: 90000,
          cashCents: 0,
          cash_cents: 0,
          passengerCount: 6,
          passenger_count: 6,
          status: 'COMPLETED'
        }
      ],
      payments: [
        {
          clientLocalId: 'PAY-' + trip1Id,
          client_local_id: 'PAY-' + trip1Id,
          tripBusinessId: trip1Id,
          trip_business_id: trip1Id,
          routeName: route,
          route_name: route,
          provider: 'TELEBIRR',
          amountCents: 90000,
          amount_cents: 90000,
          reference: 'TB-' + trip1Id,
          provider_transaction_ref: 'TB-' + trip1Id,
          eventTimestamp: '2026-11-20T09:16:00.000Z',
          smsReceivedTimestamp: '2026-11-20T09:16:00.000Z',
          timeStr: '12:16 PM',
          payerName: 'Telebirr Auto-Captured',
          status: 'CONFIRMED',
          isAutoRegistered: true
        },
        {
          clientLocalId: 'PAY-' + trip2Id,
          client_local_id: 'PAY-' + trip2Id,
          tripBusinessId: trip2Id,
          trip_business_id: trip2Id,
          routeName: route,
          route_name: route,
          provider: 'TELEBIRR',
          amountCents: 90000,
          amount_cents: 90000,
          reference: 'TB-' + trip2Id,
          provider_transaction_ref: 'TB-' + trip2Id,
          eventTimestamp: '2026-11-20T09:17:30.000Z',
          smsReceivedTimestamp: '2026-11-20T09:17:30.000Z',
          timeStr: '12:17 PM',
          payerName: 'Telebirr Auto-Captured',
          status: 'CONFIRMED',
          isAutoRegistered: true
        }
      ],
      cashCollections: []
    };

    const pushRes = await fetch(`${BASE_URL}/sync/push`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`
      },
      body: JSON.stringify(syncPayload)
    });
    const pushData = await pushRes.json();

    assert(pushRes.status === 201 || pushRes.status === 200, 'POST /sync/push returns HTTP 200/201', pushRes.status);
    assert(pushData.success === true, 'POST /sync/push response indicates success', JSON.stringify(pushData));
    assert(pushData.processedTrips === 2, '2 trips successfully processed into cloud database', pushData.processedTrips);
    assert(pushData.processedPayments === 2, '2 payments successfully processed into cloud database', pushData.processedPayments);

    // 3. Test Sync Pull: Ensure cloud records can be retrieved by Gashaw
    const pullRes = await fetch(`${BASE_URL}/sync/pull`, {
      headers: { Authorization: `Bearer ${token}` }
    });
    const pullData = await pullRes.json();
    assert(pullRes.status === 200, 'GET /sync/pull returns HTTP 200', pullRes.status);
    assert(pullData.trips.length >= 2, 'Pushed trips returned in cloud history', `Count: ${pullData.trips.length}`);
    assert(pullData.payments.length >= 2, 'Pushed payments returned in cloud history', `Count: ${pullData.payments.length}`);

    // Verify trip properties
    const foundTrip1 = pullData.trips.find(t => t.id === trip1Id);
    assert(!!foundTrip1 && foundTrip1.telebirrCollectionCents === 90000, 'Trip 1 telebirrCollectionCents is 90000 ETB cents', JSON.stringify(foundTrip1));
    const foundTrip2 = pullData.trips.find(t => t.id === trip2Id);
    assert(!!foundTrip2 && foundTrip2.telebirrCollectionCents === 90000, 'Trip 2 telebirrCollectionCents is 90000 ETB cents', JSON.stringify(foundTrip2));

    // 4. Test Server-Side Summary (/sync/summary)
    const sumRes = await fetch(`${BASE_URL}/sync/summary`, {
      headers: { Authorization: `Bearer ${token}` }
    });
    const sumData = await sumRes.json();
    assert(sumRes.status === 200, 'GET /sync/summary returns HTTP 200', sumRes.status);
    assert(sumData.totalGrossCents === 180000, 'Server-side Total Gross Revenue is 180,000 cents (ETB 1,800.00)', sumData.totalGrossCents);
    assert(sumData.totalGrossFormatted === 'ETB 1800.00', 'Formatted Total Gross Revenue is ETB 1800.00', sumData.totalGrossFormatted);
    assert(sumData.zeroVarianceAudit === true, 'Server-side financial zero-variance audit passed', sumData.zeroVarianceAudit);
    assert(sumData.confirmedCount >= 2, 'Confirmed payment count is at least 2', sumData.confirmedCount);

    await new Promise(r => setTimeout(r, 600)); // 5. Test Reports Endpoint (/reports/daily)
    // Pass the date of the test trips (2026-11-20)
    const repRes = await fetch(`${BASE_URL}/reports/daily?date=2026-11-20`, {
      headers: { Authorization: `Bearer ${token}` }
    });
    const repData = await repRes.json();
    assert(repRes.status === 200, 'GET /reports/daily returns HTTP 200', repRes.status);
    assert(repData.telebirrGrossCents === 180000, 'Daily report telebirrGrossCents is 180,000', repData.telebirrGrossCents);
    assert(repData.totalGrossRevenueCents === 180000, 'Daily report totalGrossRevenueCents is 180,000 (ETB 1,800.00)', repData.totalGrossRevenueCents);
    assert(repData.netDriverTakeHomeCents === 180000, 'Daily report netDriverTakeHomeCents is 180,000 (ETB 1,800.00)', repData.netDriverTakeHomeCents);

    // 6. Test Data Isolation: An unauthenticated or new user must NOT see Gashaw's revenue
    const cleanUser = await prisma.user.create({
      data: {
        phoneNumber: '+251999887766',
        phoneNumberNormalized: '+251999887766',
        fullName: 'Clean Test Driver',
        role: 'INDIVIDUAL_DRIVER',
        accountStatus: 'ACTIVE',
        subscriptions: {
          create: {
            planId: 'free-trial',
            status: 'TRIAL',
            startDate: new Date(),
            expiryDate: new Date(Date.now() + 7 * 86400000)
          }
        }
      }
    });

    const cleanToken = jwt.sign(
      { sub: cleanUser.id, id: cleanUser.id, phoneNumber: cleanUser.phoneNumber, role: cleanUser.role },
      process.env.JWT_SECRET || 'rideledger-super-secure-production-ready-jwt-key-et-2026',
      { expiresIn: '1d' }
    );

    const cleanSumRes = await fetch(`${BASE_URL}/sync/summary`, {
      headers: { Authorization: `Bearer ${cleanToken}` }
    });
    const cleanSumData = await cleanSumRes.json();
    assert(cleanSumData.totalGrossCents === 0, 'Clean new user has exactly 0 ETB total gross revenue', cleanSumData.totalGrossCents);
    assert(cleanSumData.confirmedCount === 0, 'Clean new user has 0 confirmed payments', cleanSumData.confirmedCount);

    const cleanPullRes = await fetch(`${BASE_URL}/sync/pull`, {
      headers: { Authorization: `Bearer ${cleanToken}` }
    });
    const cleanPullData = await cleanPullRes.json();
    assert(cleanPullData.trips.length === 0, 'Clean new user has 0 trips in cloud history', cleanPullData.trips.length);

    // Cleanup test user
    await prisma.userSubscription.deleteMany({ where: { userId: cleanUser.id } });
    await prisma.user.delete({ where: { id: cleanUser.id } });

  } catch (err) {
    console.error('Test suite error:', err);
    failed++;
  } finally {
    await prisma.$disconnect();
  }

  console.log('\n=====================================================');
  console.log(`RESULTS: ${passed} PASSED, ${failed} FAILED`);
  console.log('=====================================================');
}

runSuite();
