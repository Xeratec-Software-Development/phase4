import com.helger.phase4.cef.Phase4CEFSender;
import com.helger.phase4.sender.ESimpleUserMessageSendResult;
import com.helger.phase4.util.Phase4Exception;
import com.helger.security.keystore.EKeyStoreType;

import java.nio.charset.StandardCharsets;

/**
 * Send CEF-compliant AS4 message to Domibus C3
 * This uses the Phase4 CEF profile which may match Domibus configuration
 */
public class SendToDomibusCEF {
    
    // DOMIBUS CONFIGURATION
    private static final String DOMIBUS_URL = "https://corner3.ub-main.ubr-domibus.com/domibus/services/msh";
    
    // PARTY CONFIGURATION - From Domibus PMode
    private static final String FROM_PARTY_ID = "UNIVERSITYBANK";  // Sender (your organization)
    private static final String TO_PARTY_ID = "domibus-testcorner3";  // Receiver (Corner 3)
    
    // PARTY ID TYPE
    private static final String PARTY_ID_TYPE = "http://docs.oasis-open.org/bdxr/AS4/1";
    
    // SERVICE/ACTION - Must match Domibus PMode leg configuration
    private static final String SERVICE = "bdx:noprocess";  // testService1
    private static final String ACTION = "bdx-docid-qns::urn:oasis:names:specification:ubl:schema:xsd:Invoice-2::Invoice##DBNAlliance-1.0-data-Core";  // tc1Action
    
    // AGREEMENT
    private static final String AGREEMENT = "https://dbnalliance.org/agreements/access_point.html";
    
    // KEYSTORE
    private static final String KEYSTORE_PATH = "/Users/carlasiala/Documents/GitHub/phase4/phase4-server-webapp/src/main/resources/keys/dummy-pw-test.jks";
    private static final String KEYSTORE_PASSWORD = "testtest";
    private static final String KEY_ALIAS = "ph-as4";
    
    public static void main(String[] args) {
        try {
            
            // Your business document - UBL Invoice matching the action schema
            String businessDocument = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                "<Invoice xmlns=\"urn:oasis:names:specification:ubl:schema:xsd:Invoice-2\" " +
                "xmlns:cac=\"urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2\" " +
                "xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\">" +
                "  <cbc:UBLVersionID>2.1</cbc:UBLVersionID>" +
                "  <cbc:CustomizationID>DBNAlliance-1.0</cbc:CustomizationID>" +
                "  <cbc:ID>INV-2025-001</cbc:ID>" +
                "  <cbc:IssueDate>2025-11-15</cbc:IssueDate>" +
                "  <cbc:InvoiceTypeCode>380</cbc:InvoiceTypeCode>" +
                "  <cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>" +
                "  <cac:AccountingSupplierParty>" +
                "    <cac:Party>" +
                "      <cac:PartyName><cbc:Name>UNIVERSITYBANK</cbc:Name></cac:PartyName>" +
                "    </cac:Party>" +
                "  </cac:AccountingSupplierParty>" +
                "  <cac:AccountingCustomerParty>" +
                "    <cac:Party>" +
                "      <cac:PartyName><cbc:Name>Test Customer</cbc:Name></cac:PartyName>" +
                "    </cac:Party>" +
                "  </cac:AccountingCustomerParty>" +
                "  <cac:LegalMonetaryTotal>" +
                "    <cbc:PayableAmount currencyID=\"EUR\">1000.00</cbc:PayableAmount>" +
                "  </cac:LegalMonetaryTotal>" +
                "</Invoice>";
            
            // Send using CEF profile
            ESimpleUserMessageSendResult result = Phase4CEFSender.builder()
                .httpClientFactory(null) // Use default
                .cryptoFactory(new com.helger.phase4.crypto.AS4CryptoFactoryInMemoryKeyStore(
                    EKeyStoreType.JKS,
                    KEYSTORE_PATH,
                    KEYSTORE_PASSWORD,
                    KEY_ALIAS,
                    KEYSTORE_PASSWORD
                ))
                .fromPartyIDType(PARTY_ID_TYPE)
                .fromPartyID(FROM_PARTY_ID)
                .fromRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/initiator")
                .toPartyIDType(PARTY_ID_TYPE)
                .toPartyID(TO_PARTY_ID)
                .toRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/responder")
                .service(SERVICE, null)
                .action(ACTION)
                .agreementRef(AGREEMENT)
                .conversationID("conv-" + System.currentTimeMillis())
                // Add required message properties from PMode
                .addMessageProperty("originalSender", "urn:oasis:names:tc:ebcore:partyid-type:unregistered:UNIVERSITYBANK")
                .addMessageProperty("finalRecipient", "urn:oasis:names:tc:ebcore:partyid-type:unregistered:domibus-testcorner3")
                .payload(businessDocument.getBytes(StandardCharsets.UTF_8))
                .sendMessageAndCheckForReceipt(DOMIBUS_URL);
            
            System.out.println("✓ Message sent successfully!");
            System.out.println("  Result: " + result);
            
        } catch (Phase4Exception e) {
            System.err.println("✗ Failed to send message:");
            System.err.println("  Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
