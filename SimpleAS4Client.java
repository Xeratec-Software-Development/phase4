import com.helger.phase4.CAS4;
import com.helger.phase4.client.AS4ClientUserMessage;
import com.helger.phase4.crypto.AS4CryptoFactoryInMemoryKeyStore;
import com.helger.phase4.model.ESoapVersion;
import com.helger.phase4.model.message.MessageHelperMethods;
import com.helger.phase4.util.AS4ResourceHelper;
import com.helger.security.keystore.EKeyStoreType;
import com.helger.security.keystore.KeyStoreAndKeyDescriptor;
import com.helger.commons.collection.impl.CommonsArrayList;
import com.helger.phase4.model.pmode.leg.PModeLegBusinessInformation;

/**
 * Simple standalone AS4 client to send a test message to the phase4 server.
 * 
 * Usage: javac -cp "phase4-lib/target/*:phase4-lib/target/lib/*" SimpleAS4Client.java
 *        java -cp ".:phase4-lib/target/*:phase4-lib/target/lib/*" SimpleAS4Client
 */
public class SimpleAS4Client {
    
    public static void main(String[] args) throws Exception {
        // Create resource helper
        try (final AS4ResourceHelper aResHelper = new AS4ResourceHelper()) {
            
            // Create the client
            final AS4ClientUserMessage aClient = new AS4ClientUserMessage(aResHelper);
            
            // Set SOAP version
            aClient.setSoapVersion(ESoapVersion.SOAP_12);
            
            // Set mandatory message attributes
            aClient.setAction("TestAction");
            aClient.setServiceType("TestServiceType");
            aClient.setServiceValue("TestService");
            aClient.setConversationID(MessageHelperMethods.createRandomConversationID());
            aClient.setAgreementRefValue("urn:test:agreement");
            
            // Set sender and receiver
            aClient.setFromRole(CAS4.DEFAULT_ROLE);
            aClient.setFromPartyID("TestSender");
            aClient.setToRole(CAS4.DEFAULT_ROLE);
            aClient.setToPartyID("TestReceiver");
            
            // Add some properties (optional)
            aClient.ebms3Properties().add("TestProperty", "TestValue");
            
            // Set the keystore (use the one you created)
            final var aKSD = KeyStoreAndKeyDescriptor.builder()
                    .type(EKeyStoreType.JKS)
                    .path("phase4-server-webapp/src/main/resources/keys/dummy-pw-test.jks")
                    .password("testtest")
                    .keyAlias("ph-as4")
                    .keyPassword("testtest")
                    .build();
            
            aClient.setCryptoFactory(new AS4CryptoFactoryInMemoryKeyStore(aKSD, null));
            aClient.cryptParams().setAlias(aKSD.getKeyAlias());
            
            // Optional: Add a simple text payload
            aClient.setPayload("<?xml version=\"1.0\"?><test>Hello from phase4 client!</test>");
            
            // Send the message to your local server
            final String sServerURL = "http://localhost:8080/as4";
            
            System.out.println("Sending AS4 message to " + sServerURL);
            
            try {
                aClient.sendMessageAndCheckForReceipt(sServerURL);
                System.out.println("✓ Message sent successfully!");
            } catch (Exception ex) {
                System.err.println("✗ Failed to send message: " + ex.getMessage());
                ex.printStackTrace();
            }
        }
    }
}
