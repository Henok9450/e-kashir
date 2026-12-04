const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();

async function main() {
    const userCount = await prisma.user.count();
    const tripCount = await prisma.trip.count();
    const txnCount = await prisma.transaction.count();
    const cashCount = await prisma.cashCollection.count();
    const routeCount = await prisma.routePreset.count();

    console.log("Supabase PostgreSQL Status:");
    console.log("Users:", userCount);
    console.log("Trips:", tripCount);
    console.log("Transactions:", txnCount);
    console.log("Cash Collections:", cashCount);
    console.log("Route Presets:", routeCount);
}

main().catch(console.error).finally(() => prisma.$disconnect());
