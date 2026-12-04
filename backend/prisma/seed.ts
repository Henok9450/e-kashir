import { PrismaClient } from '@prisma/client';
import * as bcrypt from 'bcryptjs';

const prisma = new PrismaClient();

async function main() {
  console.log('🌱 Seeding RideLedger database...');

  // Clean existing seed data
  await prisma.paymentAllocation.deleteMany({});
  await prisma.cashCollection.deleteMany({});
  await prisma.tripTransactionCandidate.deleteMany({});
  await prisma.smsMonitoringSession.deleteMany({});
  await prisma.transaction.deleteMany({});
  await prisma.trip.deleteMany({});
  await prisma.routePreset.deleteMany({});
  await prisma.expense.deleteMany({});
  await prisma.fleetMember.deleteMany({});
  await prisma.vehicle.deleteMany({});
  await prisma.fleet.deleteMany({});
  await prisma.driverProfile.deleteMany({});
  await prisma.auditLog.deleteMany({});
  await prisma.user.deleteMany({});

  const salt = await bcrypt.genSalt(10);
  const passwordHash = await bcrypt.hash('Password123!', salt);

  // 1. Create Fleet Owner
  const owner = await prisma.user.create({
    data: {
      phoneNumber: '0922334455',
      fullName: 'Dawit Kebede',
      email: 'dawit@boletaxi.et',
      passwordHash,
      role: 'FLEET_OWNER',
      preferredLanguage: 'EN',
    },
  });

  // 2. Create Fleet
  const fleet = await prisma.fleet.create({
    data: {
      name: 'Bole City Taxi Fleet',
      code: 'FL-BOLE01',
      contactPhone: '0922334455',
      contactEmail: 'contact@boletaxi.et',
      ownerId: owner.id,
      members: {
        create: {
          userId: owner.id,
          role: 'OWNER',
          status: 'ACTIVE',
        },
      },
    },
  });

  // 3. Create Driver User
  const driver = await prisma.user.create({
    data: {
      phoneNumber: '0911223344',
      fullName: 'Abebe Bikila',
      email: 'abebe@rideledger.et',
      passwordHash,
      role: 'INDIVIDUAL_DRIVER',
      preferredLanguage: 'EN',
      driverProfile: {
        create: {
          licenseNumber: 'ETH-DRV-98765',
          experienceYears: 6,
        },
      },
      fleetMemberships: {
        create: {
          fleetId: fleet.id,
          role: 'DRIVER',
          status: 'ACTIVE',
        },
      },
    },
  });

  // 3b. Create Shared Taxi Predefined Routes
  const route1 = await prisma.routePreset.create({
    data: {
      id: 'RT-BOLE-MEGENAGNA',
      driverId: driver.id,
      name: 'Bole Airport → Megenagna',
      startLocation: 'Bole Airport',
      destination: 'Megenagna',
      intermediateStops: 'Bole Medhanealem, Atlas, 22 Mazoria',
      description: 'Major eastern commuter corridor via Bole Medhanealem and 22 Mazoria',
      defaultFareCents: 15000, // 150 ETB
      isFavorite: true,
      sortOrder: 1,
      tripsCount: 12,
      lastUsedAt: new Date(),
    },
  });

  await prisma.routePreset.create({
    data: {
      id: 'RT-MEGENAGNA-PIASSA',
      driverId: driver.id,
      name: 'Megenagna → Piassa',
      startLocation: 'Megenagna',
      destination: 'Piassa',
      intermediateStops: 'Kazanchis, Arat Kilo, Churchill Ave',
      description: 'Central city line connecting eastern terminal to historic Piassa market',
      defaultFareCents: 10000, // 100 ETB
      isFavorite: true,
      sortOrder: 2,
      tripsCount: 8,
      lastUsedAt: new Date(Date.now() - 2 * 60 * 60 * 1000),
    },
  });

  await prisma.routePreset.create({
    data: {
      id: 'RT-PIASSA-KAZANCHIS',
      driverId: driver.id,
      name: 'Piassa → Kazanchis',
      startLocation: 'Piassa',
      destination: 'Kazanchis',
      intermediateStops: 'Churchill Ave, Stadium, UNECA',
      description: 'Business and government ministry express route',
      defaultFareCents: 8000, // 80 ETB
      isFavorite: false,
      sortOrder: 3,
      tripsCount: 5,
    },
  });

  await prisma.routePreset.create({
    data: {
      id: 'RT-MERKATO-BOLE',
      driverId: driver.id,
      name: 'Merkato → Bole',
      startLocation: 'Merkato',
      destination: 'Bole',
      intermediateStops: 'Autobus Tera, Mexico, Meskel Square, Olympia',
      description: 'Commercial trader route from Merkato market to Bole residential hubs',
      defaultFareCents: 20000, // 200 ETB
      isFavorite: false,
      sortOrder: 4,
      tripsCount: 4,
    },
  });

  await prisma.routePreset.create({
    data: {
      id: 'RT-MEGENAGNA-CMC',
      driverId: driver.id,
      name: 'Megenagna → CMC',
      startLocation: 'Megenagna',
      destination: 'CMC',
      intermediateStops: 'Gurd Shola, Athletics Village, Salite Mehret',
      description: 'Suburban commuter shuttle to CMC residential complexes',
      defaultFareCents: 12000, // 120 ETB
      isFavorite: true,
      sortOrder: 5,
      tripsCount: 15,
      lastUsedAt: new Date(Date.now() - 4 * 60 * 60 * 1000),
    },
  });

  // 4. Create Vehicle
  const vehicle = await prisma.vehicle.create({
    data: {
      registrationNumber: '03-A44556',
      make: 'Toyota',
      model: 'Corolla Sedan',
      year: 2018,
      capacity: 4,
      ownerId: owner.id,
      fleetId: fleet.id,
    },
  });

  // 5. Create Trips
  // Trip 1: 400 ETB fare - fully paid via cash + telebirr split
  const trip1 = await prisma.trip.create({
    data: {
      id: 'TR-202611-0001',
      driverId: driver.id,
      vehicleId: vehicle.id,
      fleetId: fleet.id,
      pickupLocation: 'Bole Medhanealem Cathedral',
      destinationLocation: 'Piazza / Churchill Ave',
      agreedFareCents: 40000, // 400.00 ETB
      currency: 'ETB',
      status: 'COMPLETED',
      paymentStatus: 'PAID',
      expectedMethod: 'SPLIT',
      tripSource: 'INDEPENDENT',
      passengerName: 'Kidus Tilahun',
      passengerPhone: '0911556677',
      startTime: new Date(Date.now() - 4 * 60 * 60 * 1000),
      completionTime: new Date(Date.now() - 3 * 60 * 60 * 1000),
      cashCollections: {
        create: {
          amountCents: 10000, // 100 ETB cash
          notes: 'Cash portion received at Bole',
        },
      },
    },
  });

  // Trip 2: 350 ETB fare - settled via Telebirr
  const trip2 = await prisma.trip.create({
    data: {
      id: 'TR-202611-0002',
      driverId: driver.id,
      vehicleId: vehicle.id,
      fleetId: fleet.id,
      pickupLocation: 'CMC Michael Roundabout',
      destinationLocation: 'Mexico Square / AU Headquarters',
      agreedFareCents: 35000, // 350.00 ETB
      currency: 'ETB',
      status: 'COMPLETED',
      paymentStatus: 'PAID',
      expectedMethod: 'TELEBIRR',
      tripSource: 'RIDE',
      passengerName: 'Almaz Ayana',
      passengerPhone: '0911223344',
      startTime: new Date(Date.now() - 2 * 60 * 60 * 1000),
      completionTime: new Date(Date.now() - 1 * 60 * 60 * 1000),
    },
  });

  // Trip 3: 250 ETB fare - 100 cash received, 150 outstanding
  const trip3 = await prisma.trip.create({
    data: {
      id: 'TR-202611-0003',
      driverId: driver.id,
      vehicleId: vehicle.id,
      fleetId: fleet.id,
      pickupLocation: 'Sarbet International Clinic',
      destinationLocation: 'Arat Kilo Science Campus',
      agreedFareCents: 25000, // 250.00 ETB
      currency: 'ETB',
      status: 'COMPLETED',
      paymentStatus: 'PARTIALLY_PAID',
      expectedMethod: 'SPLIT',
      tripSource: 'INDEPENDENT',
      passengerName: 'Ermias Hagos',
      passengerPhone: '0933445566',
      startTime: new Date(Date.now() - 30 * 60 * 1000),
      completionTime: new Date(Date.now() - 5 * 60 * 1000),
      cashCollections: {
        create: {
          amountCents: 10000, // 100 ETB cash
          notes: 'Passenger promised Telebirr transfer for remaining 150 ETB',
        },
      },
    },
  });

  // 6. Create Telebirr Transactions & Allocations
  // Transaction 1: 300 ETB Telebirr received for Trip 1
  const tx1 = await prisma.transaction.create({
    data: {
      id: 'TX-5A9B8C7D2026',
      providerTransactionRef: '5A9B8C7D',
      providerName: 'TELEBIRR',
      amountCents: 30000, // 300.00 ETB
      currency: 'ETB',
      source: 'SMS_SHARE',
      verificationStatus: 'USER_CONFIRMED',
      transactionTimestamp: new Date(Date.now() - 3 * 60 * 60 * 1000),
      rawMessageText:
        'Dear customer, you have received ETB 300.00 from KIDUS TILAHUN (0911556677) on 16/11/2026 09:15:30. Transaction number is 5A9B8C7D. Your current balance is ETB 1,250.50. Thank you for using telebirr!',
      senderName: 'KIDUS TILAHUN',
      senderPhone: '0911556677',
      driverId: driver.id,
      paymentAllocations: {
        create: {
          tripId: trip1.id,
          allocatedCents: 30000,
          allocationType: 'DRIVER_CONFIRMED',
          status: 'CONFIRMED',
          allocatedBy: driver.id,
          notes: 'Reconciled split Telebirr portion for TR-202611-0001',
        },
      },
    },
  });

  // Transaction 2: 350 ETB Telebirr received for Trip 2
  const tx2 = await prisma.transaction.create({
    data: {
      id: 'TX-CR8829102026',
      providerTransactionRef: 'CR882910',
      providerName: 'TELEBIRR',
      amountCents: 35000, // 350.00 ETB
      currency: 'ETB',
      source: 'SMS_SHARE',
      verificationStatus: 'USER_CONFIRMED',
      transactionTimestamp: new Date(Date.now() - 1 * 60 * 60 * 1000),
      rawMessageText:
        'Dear customer, you have received ETB 350.00 from ALMAZ AYANA on 16/11/2026 10:10:00. Transaction number is CR882910. Thank you for using telebirr!',
      senderName: 'ALMAZ AYANA',
      driverId: driver.id,
      paymentAllocations: {
        create: {
          tripId: trip2.id,
          allocatedCents: 35000,
          allocationType: 'DRIVER_CONFIRMED',
          status: 'CONFIRMED',
          allocatedBy: driver.id,
          notes: 'Full fare settlement for TR-202611-0002',
        },
      },
    },
  });

  // 7. Create Driver Expenses
  await prisma.expense.create({
    data: {
      driverId: driver.id,
      vehicleId: vehicle.id,
      fleetId: fleet.id,
      category: 'FUEL',
      amountCents: 45000, // 450 ETB fuel
      currency: 'ETB',
      paymentMethod: 'CASH',
      notes: 'Bole Airport Total fuel refill',
    },
  });

  await prisma.expense.create({
    data: {
      driverId: driver.id,
      vehicleId: vehicle.id,
      fleetId: fleet.id,
      category: 'CAR_WASH',
      amountCents: 15000, // 150 ETB car wash
      currency: 'ETB',
      paymentMethod: 'CASH',
      notes: 'Piazza car wash service',
    },
  });

  console.log('✅ Seed completed successfully:');
  console.log('👤 Driver: 0911223344 / Password123!');
  console.log('👑 Fleet Owner: 0922334455 / Password123!');
}

main()
  .catch((e) => {
    console.error(e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
