const { PrismaClient, Prisma } = require('@prisma/client');
const path = require('path');
require('dotenv').config({ path: path.join(__dirname, '..', '.env') });

async function testRepeatableRead() {
  const prisma = new PrismaClient({
    datasources: { db: { url: process.env.DIRECT_URL } },
  });

  try {
    const res = await prisma.$transaction(
      async (tx) => {
        const users = await tx.user.findMany();
        const trips = await tx.trip.findMany();
        const transactions = await tx.transaction.findMany();
        return { users: users.length, trips: trips.length, transactions: transactions.length };
      },
      {
        isolationLevel: Prisma.TransactionIsolationLevel.RepeatableRead,
        timeout: 60000,
      }
    );
    console.log('REPEATABLE READ SUCCESSFUL:', res);
  } finally {
    await prisma.$disconnect();
  }
}

testRepeatableRead().catch(err => {
  console.error('Failed:', err);
  process.exit(1);
});
