require('dotenv').config({path:'backend/.env'});
const { PrismaClient } = require('@prisma/client');
const p = new PrismaClient();

async function run() {
  const u = await p.user.updateMany({
    where: { phoneNumberNormalized: '+251933738330' },
    data: { pinHash: null, failedPinAttempts: 0, pinLockoutUntil: null }
  });
  console.log('Cleared PIN for +251933738330:', u);
}

run().catch(console.error).finally(() => p.$disconnect());
