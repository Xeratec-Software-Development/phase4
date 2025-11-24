# Sending to Domibus Corner 3 from Phase4

This guide shows how to use Phase4 as a **Corner 2 (sender)** to send AS4 messages to your Domibus **Corner 3 (receiver)**.

## 📋 Configuration from Your PMode

Based on your Domibus PMode configuration:

| Parameter             | Value                                                          |
| --------------------- | -------------------------------------------------------------- |
| **Endpoint**          | `https://corner3.ub-main.ubr-domibus.com/domibus/services/msh` |
| **Responder Parties** | `domibus-testcorner3`, `UNIVERSITYBANK`                        |
| **Party ID Type**     | `http://docs.oasis-open.org/bdxr/AS4/1`                        |
| **Agreement**         | `https://dbnalliance.org/agreements/access_point.html`         |

### Available Legs (2 options)

#### 1. **pushTestcase1tc1Action** (DBNAlliance Invoice)

- **Service:** `bdx:noprocess`
- **Action:** `bdx-docid-qns::urn:oasis:names:specification:ubl:schema:xsd:Invoice-2::Invoice##DBNAlliance-1.0-data-Core`
- **Payload:** UBL Invoice 2.1
- **Compression:** ✅ Yes
- **Security:** eDeliveryAS4Policy_BST
- **Use case:** Production DBNAlliance invoices

#### 2. **testServiceCase** (Simple Test)

- **Service:** `http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/service`
- **Action:** `http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/test`
- **Payload:** Any XML
- **Compression:** ✅ Yes
- **Properties Required:** `originalSender`, `finalRecipient`
- **Use case:** Testing connectivity

## 🚀 Quick Start

### Option 1: Simple Test (Recommended First)

```bash
cd /Users/carlasiala/Documents/GitHub/phase4
./send-to-domibus.sh SendToDomibusSimple
```

This sends a simple test message using the `testServiceCase` leg.

### Option 2: UBL Invoice

```bash
./send-to-domibus.sh SendToDomibusCEF
```

This sends a UBL Invoice 2.1 using the `pushTestcase1tc1Action` leg.

## 🔐 Security Configuration

### Current Setup (Test Mode)

- Using test keystore: `dummy-pw-test.jks`
- Self-signed certificate
- **⚠️ This will likely fail with HTTPS endpoint!**

### For Production

You need to:

1. **Get proper certificates** that match Domibus trust chain
2. **Import Domibus certificate** to your truststore
3. **Configure mutual TLS** if required

#### Update keystore path in the Java files:

```java
private static final String KEYSTORE_PATH = "/path/to/your/production.jks";
private static final String KEYSTORE_PASSWORD = "your-password";
private static final String KEY_ALIAS = "your-alias";
```

## 🔧 Troubleshooting

### SSL/TLS Errors

If you get certificate errors (likely with HTTPS):

```bash
# Option 1: Disable SSL verification (TESTING ONLY!)
# Add this to the sender code before sending:
System.setProperty("com.helger.httpclient.disableSslChecks", "true");
```

```java
// Option 2: Configure truststore properly
.cryptoFactory(new AS4CryptoFactoryInMemoryKeyStore(
    EKeyStoreType.JKS,
    KEYSTORE_PATH,
    KEYSTORE_PASSWORD,
    KEY_ALIAS,
    KEYSTORE_PASSWORD,
    EKeyStoreType.JKS,
    "/path/to/truststore.jks",  // Add truststore
    "truststore-password"
))
```

### Party ID Mismatch

If Domibus rejects with "Unknown party":

- Verify `FROM_PARTY_ID` and `TO_PARTY_ID` match exactly
- Check party ID type is correct
- Review Domibus PMode parties section

### Service/Action Not Found

If you get "PMode not found":

- Ensure service/action exactly match one of the leg configurations
- Check if the leg is included in the process configuration
- Verify responder party is listed in the process

### Message Properties Missing

For `testServiceCase` leg, you MUST include:

- `originalSender` property
- `finalRecipient` property

These are already configured in `SendToDomibusSimple.java`.

## 📝 Message Monitoring

### Check Domibus Logs

On your Domibus server:

```bash
tail -f /path/to/domibus/logs/domibus.log
```

Look for:

- Message received confirmation
- PMode matching details
- Any validation errors

### Check Phase4 Output

The sender will print:

- ✓ Success with result details
- ✗ Error with troubleshooting hints

## 🔄 Next Steps

1. **Test connectivity** with `SendToDomibusSimple`
2. **Fix certificate issues** (if any)
3. **Send real invoice** with `SendToDomibusCEF`
4. **Configure backend processing** in Domibus to handle received messages
5. **Set up monitoring** and error handling

## 📚 Files Created

- `SendToDomibusSimple.java` - Simple test message sender
- `SendToDomibusCEF.java` - UBL Invoice sender
- `send-to-domibus.sh` - Compile and run script
- `DOMIBUS_CORNER3_SETUP.md` - This guide

## ❓ Common Questions

**Q: Which leg should I use?**
A: Start with `testServiceCase` (SendToDomibusSimple) to verify connectivity, then switch to `pushTestcase1tc1Action` (SendToDomibusCEF) for real invoices.

**Q: Do I need to configure PModes in Phase4?**
A: No! Phase4 client directly specifies all parameters. Only Domibus (receiver) needs PMode configuration.

**Q: Can I send to both corner3 and UNIVERSITYBANK?**
A: Yes, just change `TO_PARTY_ID` in the Java file. Both are configured as responder parties.

**Q: What about receipts?**
A: The code uses `.sendMessageAndCheckForReceipt()` which waits for AS4 receipt. Domibus should send one automatically per your PMode (nonRepudiation=true).
