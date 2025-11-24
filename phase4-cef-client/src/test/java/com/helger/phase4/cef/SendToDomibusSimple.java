package com.helger.phase4.cef;

import java.util.Locale;

import com.helger.mime.CMimeType;
import com.helger.peppolid.simple.participant.SimpleParticipantIdentifier;
import com.helger.phase4.CAS4;
import com.helger.phase4.attachment.AS4OutgoingAttachment;
import com.helger.phase4.crypto.AS4CryptoFactoryInMemoryKeyStore;
import com.helger.phase4.sender.EAS4UserMessageSendResult;
import com.helger.security.keystore.EKeyStoreType;
import com.helger.security.keystore.KeyStoreHelper;
import com.helger.security.keystore.LoadedKeyStore;
import com.helger.servlet.mock.MockServletContext;
import com.helger.web.scope.mgr.WebScopeManager;
import com.helger.web.scope.mgr.WebScoped;

/**
 * Send simple test message to Domibus C3 using testServiceCase leg
 */
public class SendToDomibusSimple {
    
    // DOMIBUS CONFIGURATION
    private static final String DOMIBUS_URL = "https://corner3.ub-main.ubr-domibus.com/domibus/services/msh";
    
    // PARTY CONFIGURATION
    private static final String FROM_PARTY_ID = "UNIVERSITYBANK";
    private static final String TO_PARTY_ID = "domibus-testcorner3";
    private static final String PARTY_ID_TYPE = "http://docs.oasis-open.org/bdxr/AS4/1";
    
    // SERVICE/ACTION - Using testServiceCase leg (simpler)
    private static final String SERVICE = "http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/service";
    private static final String ACTION = "http://docs.oasis-open.org/ebxml-msg/ebms/v3.0/ns/core/200704/test";
    
    // KEYSTORE
    private static final String KEYSTORE_PATH = "../phase4-server-webapp/src/main/resources/keys/dummy-pw-test.jks";
    private static final String KEYSTORE_PASSWORD = "testtest";
    private static final String KEY_ALIAS = "ph-as4";
    
    public static void main(String[] args) {
        // Initialize web scope (required for Phase4)
        WebScopeManager.onGlobalBegin(MockServletContext.create());
        
        try (final WebScoped w = new WebScoped()) {
            // TEMPORARY: Disable SSL verification for testing with self-signed cert
            System.setProperty("com.helger.httpclient.disableSslChecks", "true");
            
            // Load keystore
            final LoadedKeyStore aLKS = KeyStoreHelper.loadKeyStore(
                EKeyStoreType.JKS,
                KEYSTORE_PATH,
                KEYSTORE_PASSWORD.toCharArray()
            );
            if (aLKS.isFailure()) {
                throw new RuntimeException("Failed to load keystore: " + aLKS.getErrorText(Locale.US));
            }
            
            // Create crypto factory
            final AS4CryptoFactoryInMemoryKeyStore cryptoFactory = 
                new AS4CryptoFactoryInMemoryKeyStore(
                    aLKS.getKeyStore(),
                    KEY_ALIAS,
                    KEYSTORE_PASSWORD.toCharArray(),
                    null  // No separate truststore for now
                );
            
            // Simple test message
            String businessDocument = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                "<TestMessage xmlns=\"http://test.domibus.eu\">" +
                "  <MessageId>TEST-" + System.currentTimeMillis() + "</MessageId>" +
                "  <Timestamp>" + java.time.Instant.now() + "</Timestamp>" +
                "  <Content>Hello from Phase4 to Domibus Corner 3!</Content>" +
                "</TestMessage>";
            
            System.out.println("========================================");
            System.out.println("Sending test message to Domibus Corner 3");
            System.out.println("========================================");
            System.out.println("URL:     " + DOMIBUS_URL);
            System.out.println("From:    " + FROM_PARTY_ID);
            System.out.println("To:      " + TO_PARTY_ID);
            System.out.println("Service: " + SERVICE);
            System.out.println("Action:  " + ACTION);
            System.out.println("========================================");
            System.out.println();
            
            // Send using CEF profile
            final EAS4UserMessageSendResult result = Phase4CEFSender.builder()
                .cryptoFactory(cryptoFactory)
                .senderParticipantID(new SimpleParticipantIdentifier("connectivity-partid-qns", FROM_PARTY_ID))
                .receiverParticipantID(new SimpleParticipantIdentifier("connectivity-partid-qns", TO_PARTY_ID))
                .fromPartyIDType(PARTY_ID_TYPE)
                .fromPartyID(FROM_PARTY_ID)
                .fromRole(CAS4.DEFAULT_INITIATOR_URL)
                .toPartyIDType(PARTY_ID_TYPE)
                .toPartyID(TO_PARTY_ID)
                .toRole(CAS4.DEFAULT_RESPONDER_URL)
                .service(null, SERVICE)
                .action(ACTION)
                .conversationID("conv-" + System.currentTimeMillis())
                .payload(AS4OutgoingAttachment.builder()
                    .data(businessDocument.getBytes("UTF-8"))
                    .filename("businessContentPayload")
                    .mimeType(CMimeType.TEXT_XML)
                    .contentID("message")
                    .build())
                .receiverEndpointDetails(null, DOMIBUS_URL)
                .sendMessageAndCheckForReceipt();
            
            System.out.println();
            System.out.println("✓✓✓ SUCCESS ✓✓✓");
            System.out.println("Message sent successfully!");
            System.out.println("Result: " + result);
            System.out.println();
            
        } catch (Exception e) {
            System.err.println();
            System.err.println("✗✗✗ FAILED ✗✗✗");
            System.err.println("Error: " + e.getMessage());
            System.err.println();
            e.printStackTrace();
            
            System.err.println();
            System.err.println("Common troubleshooting:");
            System.err.println("  1. Check Domibus is accessible at the URL");
            System.err.println("  2. Verify party IDs match Domibus PMode");
            System.err.println("  3. Check certificate trust chain");
            System.err.println("  4. Review Domibus logs for detailed error");
            System.err.println();
            
            System.exit(1);
        } finally {
            WebScopeManager.onGlobalEnd();
        }
    }
}
