const argon2 = require('argon2');
const hash = '$argon2id$v=19$m=65536,t=3,p=4$6OxapXdMao0yiFRsjwP8Bg$0alM5rDJV7apHmnkaCjtoWV0atPzbnYaSqu2k3C6aKE';
async function test() {
  const candidates = ['123456', '000000', '654321', '111111', '123123', '093373', '738330', '933738', '112233', '223344', '121212', '251933', '1234', '1122', '0000'];
  for (const c of candidates) {
    if (await argon2.verify(hash, c)) {
      console.log('FOUND MATCHING PIN:', c);
      return;
    }
  }
  console.log('No common pin matched');
}
test();
