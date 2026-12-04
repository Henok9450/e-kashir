require('dotenv').config();
const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();

async function check() {
    console.log('--- Checking Supabase PostgreSQL records ---');
    const user = await prisma.user.findFirst({
        where: {
            OR: [
                { fullName: { contains: 'Gashaw', mode: 'insensitive' } },
                { phoneNumber: { contains: '933738330' } }
            ]
        },
        include: { driverProfile: true, vehicles: true, subscriptions: true }
    });
    console.log('User:', JSON.stringify(user, null, 2));

    if (user) {
        const trips = await prisma.trip.findMany({ where: { driverId: user.id } });
        console.log('Trips count in Supabase for user:', trips.length);
        console.log('Trips:', JSON.stringify(trips, null, 2));

        const txns = await prisma.transaction.findMany({ where: { driverId: user.id } });
        console.log('Transactions count in Supabase for user:', txns.length);
        console.log('Transactions:', JSON.stringify(txns, null, 2));

        const cash = await prisma.cashCollection.findMany({ where: { driverId: user.id } });
        console.log('Cash collections count in Supabase:', cash.length);
        console.log('Cash collections:', JSON.stringify(cash, null, 2));

        const allocations = await prisma.paymentAllocation.findMany({
            where: { trip: { driverId: user.id } }
        });
        console.log('Allocations count in Supabase:', allocations.length);
        console.log('Allocations:', JSON.stringify(allocations, null, 2));
    }

    const allTrips = await prisma.trip.findMany({ take: 10, orderBy: { createdAt: 'desc' } });
    console.log('\n--- Latest 10 trips in Supabase across all users ---');
    console.log(JSON.stringify(allTrips.map(t => ({ id: t.id, routeName: t.routeName, driverId: t.driverId, telebirrCents: t.telebirrCollectionCents, cashCents: t.cashCents, startTime: t.startTime, status: t.status })), null, 2));

    const allTxns = await prisma.transaction.findMany({ take: 10, orderBy: { createdAt: 'desc' } });
    console.log('\n--- Latest 10 transactions in Supabase across all users ---');
    console.log(JSON.stringify(allTxns.map(t => ({ id: t.id, driverId: t.driverId, amountCents: t.amountCents, status: t.status, ref: t.providerTransactionRef, rawMessage: t.rawMessageText })), null, 2));
}

check().catch(console.error).finally(() => prisma.$disconnect());
