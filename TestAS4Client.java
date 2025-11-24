import com.helger.phase4.client.AS4ClientUserMessage;
import com.helger.phase4.util.AS4ResourceHelper;
import com.helger.phase4.attachment.AS4OutgoingAttachment;
import com.helger.phase4.attachment.WSS4JAttachment;

/**
 * Simple test client to send AS4 message to localhost:8080
 */
public class TestAS4Client {
    public static void main(String[] args) throws Exception {
        try (AS4ResourceHelper aResHelper = new AS4ResourceHelper()) {
            // Create client
            AS4ClientUserMessage aClient = new AS4ClientUserMessage(aResHelper);
            
            // Basic settings
            aClient.setAction("TestAction");
            aClient.setServiceType("TestService");
            aClient.setServiceValue("TestService");
            aClient.setConversationID("TestConversation");
            aClient.setAgreementRefValue("http://agreements.testonly.com");
            
            // Party IDs
            aClient.setFromPartyID("sender-party");
            aClient.setFromRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/initiator");
            aClient.setToPartyID("receiver-party");
            aClient.setToRole("http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/responder");
            
            // Add a simple payload
            aClient.setPayload(AS4OutgoingAttachment.builder()
                .data("Hello from Phase4 Test Client!".getBytes())
                .mimeTypeXML());
            
            // Send to local server
            System.out.println("Sending AS4 message to http://localhost:8080/as4");
            aClient.sendMessage("http://localhost:8080/as4");
            System.out.println("Message sent successfully!");
        }
    }
}
