# Stage 2: SMS & Telebirr Ingestion Assessment

## 1. SMS Pipeline Architecture

```mermaid
sequenceDiagram
    participant Telecom as Ethio Telecom / Telebirr
    participant OS as Android Telephony Subsystem
    participant Receiver as SmsReceiver.java (Priority 999)
    participant Engine as MainActivity.processIncomingSmsDuringTrip
    participant Parser as Telebirr Regex Parser
    participant Ledger as Active Trip Stream

    Telecom->>OS: Incoming SMS Receipt
    OS->>Receiver: Broadcast intent (android.provider.Telephony.SMS_RECEIVED)
    Receiver->>Engine: Relays message text + timestamp
    alt No Active Trip Running
        Engine-->>Receiver: Discards message (No queue storage)
    else Active Trip Running
        Engine->>Parser: Evaluates Direction (Outgoing / Balance / Incoming)
        Parser->>Parser: Extracts Ref, Amount, Sender
        alt Parsing Fails
            Parser->>Engine: Defaults to Route Default Fare & Random Ref
        end
        Engine->>Ledger: Appends to activeTripPayments list
    end
```

---

## 2. Telebirr Format Parsing Evaluation

### 2.1 Supported Telebirr Message Formats

1. **Standard English Telebirr Format:**
   ```text
   You have received ETB 150.00 from ABEBE BIKILA (0911223344) on 16/11/2026 10:35:12. Transaction number is 5A9B8C7D. Your current balance is ETB 1,250.50. Thank you for using telebirr!
   ```
   - **Evaluation:** PASS. Correctly parses provider (`TELEBIRR`), reference (`5A9B8C7D`), amount (`15000` cents), sender name, and phone.

2. **Real Masked-Phone Transfer Format:**
   ```text
   You have received ETB 5.00 from Belayneh Tena(2519****1233)  on 16/11/2026 14:40:35. Your transaction number is DKG19DTNQB. Your current E-Money Account balance is ETB 5.00.
   Thank you for using telebirr
   Ethio telecom
   ```
   - **Evaluation:** PASS. Regular expression matches masked phone `2519****1233` and extracts reference `DKG19DTNQB`.

3. **Standard Amharic Telebirr Format:**
   ```text
   ውድ ደንበኛችን፣ ከ አበበ ቢቂላ (0911223344) 150.00 ብር በ 16/11/2026 10:35:12 ደርሶዎታል። የግብይት ቁጥር 5A9B8C7D ነው። የቴሌብር አገልግሎትን ስለተጠቀሙ እናመሰግናለን!
   ```
   - **Evaluation:** PASS in Backend; PASS in Mobile regex.

---

## 3. Vulnerability & Limitation Analysis

### 3.1 Network Delay & Provider Event Timestamp Handling
- **Risk:** During peak hours in Addis Ababa, telecom SMS deliveries are often delayed by 5 to 30 minutes.
- **Observed Behavior:**
  - In `MainActivity.java` line 558:
    ```java
    String timeStr = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date(timestampMillis));
    ```
    The mobile client records the **device receipt time (`timestampMillis`)**, completely discarding the provider's actual transaction event time stated in the SMS body (`on 16/11/2026 14:40:35`).
  - If an SMS sent during Trip #1 arrives while the driver is operating Trip #2, it is mistakenly allocated to Trip #2.
  - In contrast, the backend `MatchingEngineService` and `SmsParserService` correctly parse `providerEventTime` and correlate timestamps within a 15-minute sliding window.

### 3.2 SMS Spoofing & Verification Authenticity
- **Risk:** A passenger could send a forged SMS or forward an older receipt to the driver's phone number.
- **Observed Behavior:**
  - `SmsReceiver.java` checks whether the SMS originated from `telebirr` (case-insensitive sender check), but carrier SMS sender IDs are not cryptographically signed.
  - The application provides zero server-side verification against Telebirr APIs. While labeled "Zero-Confirm", the app cannot confirm whether funds actually settled in the driver's bank account or digital wallet.

### 3.3 Reversal and Cancellation Handling
- If a passenger sends a payment and later triggers a reversal through Ethio Telecom customer service, Telebirr transmits a reversal notice.
- The mobile app filters reversals out of incoming collections, but fails to deduct or flag the original payment in the ledger.
