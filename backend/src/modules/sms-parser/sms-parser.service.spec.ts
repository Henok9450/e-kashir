import { SmsParserService } from './sms-parser.service';

describe('SmsParserService', () => {
  let service: SmsParserService;

  beforeEach(() => {
    service = new SmsParserService();
  });

  it('should parse standard English Telebirr SMS with sender name and phone', () => {
    const raw =
      'Dear customer, you have received ETB 350.00 from ABEBE BIKILA (0911223344) on 16/11/2026 09:15:30. Transaction number is 5A9B8C7D. Your current balance is ETB 1,250.50. Thank you for using telebirr!';

    const result = service.parse(raw);

    expect(result.providerName).toBe('TELEBIRR');
    expect(result.providerTransactionRef).toBe('5A9B8C7D');
    expect(result.amountCents).toBe(35000); // 350.00 ETB
    expect(result.currency).toBe('ETB');
    expect(result.senderName).toBe('ABEBE BIKILA');
    expect(result.senderPhone).toBe('0911223344');
    expect(result.transactionType).toBe('RECEIVED');
    expect(result.confidenceScore).toBeGreaterThanOrEqual(90);
    expect(result.parsingErrors).toHaveLength(0);
  });

  it('should parse Amharic Telebirr SMS format', () => {
    const raw =
      'ውድ ደንበኛችን፣ ከ አበበ ቢቂላ (0911223344) 350.00 ብር በ 16/11/2026 09:15:30 ደርሶዎታል። የግብይት ቁጥር 5A9B8C7D ነው። የቴሌብር አገልግሎትን ስለተጠቀሙ እናመሰግናለን!';

    const result = service.parse(raw);

    expect(result.providerName).toBe('TELEBIRR');
    expect(result.providerTransactionRef).toBe('5A9B8C7D');
    expect(result.amountCents).toBe(35000);
    expect(result.currency).toBe('ETB');
    expect(result.transactionType).toBe('RECEIVED');
    expect(result.confidenceScore).toBeGreaterThanOrEqual(85);
  });

  it('should parse Commercial Bank of Ethiopia (CBE) transfer SMS', () => {
    const raw =
      'Dear Customer, ETB 500.00 transferred to your account from KEBEDE TADESSE (Txn Id: FT243219087) on 16/11/2026 11:05. CBE Mobile Banking.';

    const result = service.parse(raw);

    expect(result.providerName).toBe('CBE');
    expect(result.providerTransactionRef).toBe('FT243219087');
    expect(result.amountCents).toBe(50000);
    expect(result.transactionType).toBe('RECEIVED');
  });

  it('should parse real Telebirr transfer sample with masked phone and balance clause', () => {
    const raw =
      'You have received ETB 5.00 from Belayneh Tena(2519****1233)  on 16/11/2026 14:40:35. Your transaction number is DKG19DTNQB. Your current E-Money Account balance is ETB 5.00.\nThank you for using telebirr\nEthio telecom';

    const result = service.parse(raw);

    expect(result.providerName).toBe('TELEBIRR');
    expect(result.providerTransactionRef).toBe('DKG19DTNQB');
    expect(result.amountCents).toBe(500); // 5.00 ETB
    expect(result.currency).toBe('ETB');
    expect(result.senderName).toBe('Belayneh Tena');
    expect(result.senderPhone).toBe('2519****1233');
    expect(result.direction).toBe('INCOMING');
    expect(result.isFinancial).toBe(true);
    expect(result.parsingErrors).toHaveLength(0);
  });

  it('should handle unparseable or unknown SMS gracefully without crashing', () => {
    const raw = 'Hello friend, how are you doing today?';

    const result = service.parse(raw);

    expect(result.providerName).toBe('UNKNOWN');
    expect(result.providerTransactionRef).toBeNull();
    expect(result.amountCents).toBe(0);
    expect(result.parsingErrors.length).toBeGreaterThan(0);
  });
});
