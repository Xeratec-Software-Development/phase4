import com.helger.phase4.client.AS4ClientUserMessage;
import com.helger.phase4.util.AS4ResourceHelper;
import com.helger.phase4.attachment.AS4OutgoingAttachment;
import com.helger.phase4.crypto.AS4CryptoFactoryInMemoryKeyStore;
import com.helger.security.keystore.EKeyStoreType;
import org.apache.hc.core5.http.HttpHost;

/**
 * Send AS4 message from Phase4 to Domibus C3
 * 
 * Configure the parameters below to match your Domibus setup
 */
public class SendToDomibus {
    
    // CONFIGURE THESE FOR YOUR DOMIBUS INSTANCE
    private static final String DOMIBUS_URL = "http://your-domibus-server:8080/domibus/services/msh";
    private static final String FROM_PARTY_ID = "your-sender-party-id";
    private static final String TO_PARTY_ID = "your-receiver-party-id";
    private static final String SERVICE = "your-service-name";
    private static final String ACTION = "your-action-name";
    
    // Your keystore details (same as server)
    private static final String KEYSTORE_PATH = "phase4-server-webapp/src/main/resources/keys/dummy-pw-test.jks";
    private static final String KEYSTORE_PASSWORD = "testtest";
    private static final String KEY_ALIAS = "ph-as4";
    private static final String KEY_PASSWORD = "testtest";
    
    public static void main(String[] args) throws Exception {
        try (AS4ResourceHelper aResHelper = new AS4ResourceHelper()) {
            
            // Create the client
            AS4ClientUserMessage aClient = new AS4ClientUserMessage(aResHelper);
            
            // Set up crypto (for signing/encryption if needed)
            aClient.setCryptoFactory(new AS4CryptoFactoryInMemoryKeyStore(
                EKeyStoreType.JKS,
                KEYSTORE_PATH,
                KEYSTORE_PASSWORD,
                KEY_ALIAS,
                KEY_PASSWORD
            ));
            
            // Set party information - MUST match Domibus PMode configuration
            aClient.setFromPartyID(FROM_PARTY_ID);
            aClient.setFromRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/initiator");
            
            aClient.setToPartyID(TO_PARTY_ID);
            aClient.setToRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/responder");
            
            // Service and Action - MUST match Domibus PMode
            aClient.setServiceType(null); // or specify if needed
            aClient.setServiceValue(SERVICE);
            aClient.setAction(ACTION);
            
            // Conversation ID (optional but recommended)
            aClient.setConversationID("conv-" + System.currentTimeMillis());
            
            // Agreement (if required by your PMode)
            // aClient.setAgreementRefValue("your-agreement-id");
            
            // Add your payload
            String payload = "<YourBusinessDocument>Hello Domibus!</YourBusinessDocument>";
            aClient.setPayload(AS4OutgoingAttachment.builder()
                .data(payload.getBytes("UTF-8"))
                .mimeTypeXML()
                .compressionGZIP()); // Optional compression
            
            // Send the message
            System.out.println("Sending AS4 message to Domibus at: " + DOMIBUS_URL);
            System.out.println("From: " + FROM_PARTY_ID + " -> To: " + TO_PARTY_ID);
            System.out.println("Service: " + SERVICE + ", Action: " + ACTION);
            
            aClient.sendMessage(DOMIBUS_URL);
            
            System.out.println("Message sent successfully!");
            
        } catch (Exception e) {
            System.err.println("Failed to send message: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }
}
