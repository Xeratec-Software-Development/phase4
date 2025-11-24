import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import org.w3c.dom.Document;

import com.helger.httpclient.response.ResponseHandlerXml;
import com.helger.phase4.CAS4;
import com.helger.phase4.client.AS4ClientUserMessage;
import com.helger.phase4.client.AS4ClientSentMessage;
import com.helger.phase4.client.IAS4ClientBuildMessageCallback;
import com.helger.phase4.client.IAS4RetryCallback;
import com.helger.phase4.crypto.AS4CryptoFactoryInMemoryKeyStore;
import com.helger.phase4.crypto.ECryptoAlgorithmCrypt;
import com.helger.phase4.crypto.ECryptoAlgorithmSign;
import com.helger.phase4.crypto.ECryptoAlgorithmSignDigest;
import com.helger.phase4.crypto.ECryptoKeyIdentifierType;
import com.helger.phase4.crypto.ICryptoSessionKeyProvider;
import com.helger.phase4.dump.IAS4OutgoingDumper;
import com.helger.phase4.model.ESoapVersion;
import com.helger.phase4.util.AS4ResourceHelper;
import com.helger.security.keystore.EKeyStoreType;
import com.helger.security.keystore.KeyStoreHelper;
import com.helger.security.keystore.LoadedKeyStore;
import com.helger.servlet.mock.MockServletContext;
import com.helger.web.scope.mgr.WebScopeManager;
import com.helger.web.scope.mgr.WebScoped;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Send test message to Domibus C3 using AES-256-GCM encryption via SMP dynamic discovery
 */
public class SendToDomibusWithAES256 {
    
    // YOUR ORGANIZATION - DUNS Number
    private static final String YOUR_DUNS = "128473943";
    private static final String DUNS_SCHEME = "duns";
    
    // SMP CONFIGURATION - For dynamic discovery
    private static final String SMP_URL = "https://smpdev.ubr-domibus.com:8443/ubdev";
    private static final String DOCUMENT_TYPE_ID = "urn:oasis:names:specification:ubl:schema:xsd:invoice-2::invoice##dbnalliance-1.0-data-core";
    private static final String DOCUMENT_TYPE_SCHEME = "bdx-docid-qns";
    
    // PARTY CONFIGURATION
    private static final String FROM_PARTY_ID = "UNIVERSITYBANK";
    private static final String TO_PARTY_ID = "domibus-testcorner3";
    private static final String PARTY_ID_TYPE = "http://docs.oasis-open.org/bdxr/AS4/1";
    
    // SERVICE/ACTION - Using pushTestcase1tc1Action leg (with BST policy and encryption)
    private static final String SERVICE = "bdx:noprocess";
    private static final String ACTION = "bdx-docid-qns::urn:oasis:names:specification:ubl:schema:xsd:invoice-2::invoice##dbnalliance-1.0-data-core";
    
    // AGREEMENT - Must match PMode
    private static final String AGREEMENT = "https://dbnalliance.org/agreements/access_point.html";
    
    // KEYSTORE - Your real SMP certificate for signing
    private static final String KEYSTORE_PATH = "keystores/harmony-smp-dev.p12";
    private static final String KEYSTORE_PASSWORD = "Xeratec01";
    private static final String KEY_ALIAS = "harmony-smp-dev";
    
    /**
     * Manual SMP lookup that bypasses XML signature validation (Java 17 SHA-1 restriction workaround)
     */
    private static class SMPEndpointInfo {
        final String endpointURL;
        final X509Certificate certificate;
        
        SMPEndpointInfo(String url, X509Certificate cert) {
            this.endpointURL = url;
            this.certificate = cert;
        }
    }
    
    private static SMPEndpointInfo lookupSMPEndpoint(String participantId) throws Exception {
        // Build SMP URL for participant lookup - properly URL encode everything
        String encodedParticipant = "duns%3A%3A" + participantId;
        // URL encode the document type: replace : with %3A and # with %23
        String fullDocType = DOCUMENT_TYPE_SCHEME + "::" + DOCUMENT_TYPE_ID;
        String encodedDocType = fullDocType.replace(":", "%3A").replace("#", "%23");
        String smpLookupURL = SMP_URL + "/bdxr-smp-2/" + encodedParticipant + "/services/" + encodedDocType;
        
        System.out.println("SMP Lookup URL: " + smpLookupURL);
        
        // Disable SSL certificate validation for testing
        TrustManager[] trustAllCerts = new TrustManager[] {
            new X509TrustManager() {
                public X509Certificate[] getAcceptedIssuers() { return null; }
                public void checkClientTrusted(X509Certificate[] certs, String authType) { }
                public void checkServerTrusted(X509Certificate[] certs, String authType) { }
            }
        };
        
        SSLContext sc = SSLContext.getInstance("TLS");
        sc.init(null, trustAllCerts, new java.security.SecureRandom());
        HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
        HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);
        
        // Fetch SMP XML response (ignoring signature validation)
        URL url = new URL(smpLookupURL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Accept", "application/xml, text/xml, */*");
        
        if (conn.getResponseCode() != 200) {
            throw new Exception("SMP lookup failed: HTTP " + conn.getResponseCode());
        }
        
        // Read XML response
        StringBuilder xmlResponse = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                xmlResponse.append(line);
            }
        }
        
        String xml = xmlResponse.toString();
        System.out.println("SMP Response received (length: " + xml.length() + " bytes)");
        
        // Parse XML manually to extract endpoint URL and certificate
        Pattern urlPattern = Pattern.compile("<AddressURI>([^<]+)</AddressURI>");
        Pattern certPattern = Pattern.compile("<ContentBinaryObject[^>]*>([^<]+)</ContentBinaryObject>");
        
        Matcher urlMatcher = urlPattern.matcher(xml);
        Matcher certMatcher = certPattern.matcher(xml);
        
        if (!urlMatcher.find()) {
            throw new Exception("Could not find AddressURI in SMP response");
        }
        String endpointURL = urlMatcher.group(1).trim();
        
        if (!certMatcher.find()) {
            throw new Exception("Could not find Certificate in SMP response");
        }
        String certBase64 = certMatcher.group(1).trim();
        
        // Decode certificate
        byte[] certBytes = Base64.getDecoder().decode(certBase64);
        CertificateFactory cf = CertificateFactory.getInstance("X.509");
        X509Certificate cert = (X509Certificate) cf.generateCertificate(new ByteArrayInputStream(certBytes));
        
        System.out.println("✓ SMP Endpoint URL: " + endpointURL);
        System.out.println("✓ Certificate Subject: " + cert.getSubjectX500Principal().getName());
        
        return new SMPEndpointInfo(endpointURL, cert);
    }
    
    public static void main(String[] args) {
        // Initialize web scope (required for Phase4)
        WebScopeManager.onGlobalBegin(MockServletContext.create());
        
        try (final WebScoped w = new WebScoped()) {
            // TEMPORARY: Disable SSL verification for testing with self-signed cert
            System.setProperty("com.helger.httpclient.disableSslChecks", "true");
            
            // Load keystore
            final LoadedKeyStore aLKS = KeyStoreHelper.loadKeyStore(
                EKeyStoreType.PKCS12,
                KEYSTORE_PATH,
                KEYSTORE_PASSWORD.toCharArray()
            );
            if (aLKS.isFailure()) {
                throw new RuntimeException("Failed to load keystore: " + aLKS.getErrorText(Locale.US));
            }
            
            // Perform SMP lookup
            System.out.println("========================================");
            System.out.println("Performing SMP Dynamic Discovery");
            System.out.println("========================================");
            System.out.println("SMP Server:  " + SMP_URL);
            System.out.println("Participant: " + YOUR_DUNS);
            System.out.println("Doc Type:    " + DOCUMENT_TYPE_ID);
            System.out.println("========================================\n");
            
            SMPEndpointInfo smpInfo = lookupSMPEndpoint(YOUR_DUNS);
            
            // Create crypto factory
            final AS4CryptoFactoryInMemoryKeyStore cryptoFactory = 
                new AS4CryptoFactoryInMemoryKeyStore(
                    aLKS.getKeyStore(),
                    KEY_ALIAS,
                    KEYSTORE_PASSWORD.toCharArray(),
                    null  // No separate truststore
                );
            
            System.out.println("NOTE: Using SMP dynamic discovery");
            System.out.println("NOTE: Using AES-256-GCM encryption (Domibus Corner 3 requirement)");
            
            // Simple test message as XML
            String businessDocument = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                "<TestMessage xmlns=\"http://test.domibus.eu\">" +
                "  <MessageId>TEST-" + System.currentTimeMillis() + "</MessageId>" +
                "  <Timestamp>" + java.time.Instant.now() + "</Timestamp>" +
                "  <Content>Hello from Phase4 to Domibus Corner 3 with AES-256-GCM!</Content>" +
                "</TestMessage>";
            
            System.out.println("========================================");
            System.out.println("Sending test message to Domibus Corner 3");
            System.out.println("========================================");
            System.out.println("URL:         " + smpInfo.endpointURL);
            System.out.println("Sender:      " + DUNS_SCHEME + "::" + YOUR_DUNS + " (" + FROM_PARTY_ID + ")");
            System.out.println("Receiver:    " + TO_PARTY_ID);
            System.out.println("Service:     " + SERVICE);
            System.out.println("Action:      " + ACTION);
            System.out.println("Encryption:  AES-256-GCM");
            System.out.println("========================================\n");
            
            // Create AS4 client with resource helper
            final AS4ResourceHelper aResHelper = new AS4ResourceHelper();
            final AS4ClientUserMessage aClient = new AS4ClientUserMessage(aResHelper);
            
            // Set crypto factories
            aClient.setCryptoFactory(cryptoFactory);
            
            // Set SOAP version
            aClient.httpRetrySettings().setMaxRetries(1);
            aClient.setSoapVersion(ESoapVersion.SOAP_12);
            
            // Set parties
            aClient.setFromPartyIDType(PARTY_ID_TYPE);
            aClient.setFromPartyID(FROM_PARTY_ID);
            aClient.setFromRole(CAS4.DEFAULT_INITIATOR_URL);
            aClient.setToPartyIDType(PARTY_ID_TYPE);
            aClient.setToPartyID(TO_PARTY_ID);
            aClient.setToRole(CAS4.DEFAULT_RESPONDER_URL);
            
            // Set service and action
            aClient.setServiceType(null);
            aClient.setServiceValue(SERVICE);
            aClient.setAction(ACTION);
            
            // Set agreement
            aClient.setAgreementRefValue(AGREEMENT);
            
            // Set conversation ID
            aClient.setConversationID("conv-" + System.currentTimeMillis());
            
            // Parse XML as DOM for payload
            Document payloadDoc = DOMReader.readXMLDOM(businessDocument);
            aClient.setPayload(payloadDoc.getDocumentElement());
            
            // Configure signing with BST_DIRECT_REFERENCE
            aClient.signingParams()
                .setAlgorithmSign(ECryptoAlgorithmSign.RSA_SHA_256)
                .setAlgorithmSignDigest(ECryptoAlgorithmSignDigest.DIGEST_SHA_256)
                .setKeyIdentifierType(ECryptoKeyIdentifierType.BST_DIRECT_REFERENCE);
            
            // Configure AES-256-GCM encryption (required by Domibus Corner 3)
            // CRITICAL: Must use 256-bit session key to match Basic256GCMSha256MgfSha256 algorithm suite
            aClient.cryptParams()
                .setAlgorithmCrypt(ECryptoAlgorithmCrypt.AES_256_GCM)
                .setKeyIdentifierType(ECryptoKeyIdentifierType.ISSUER_SERIAL)
                .setSessionKeyProvider(ICryptoSessionKeyProvider.INSTANCE_RANDOM_AES_256)
                .setCertificate(smpInfo.certificate);
            
            // Send the message using low-level API
            final IAS4ClientBuildMessageCallback aCallback = null;
            final IAS4OutgoingDumper aOutgoingDumper = null;
            final IAS4RetryCallback aRetryCallback = null;
            
            final AS4ClientSentMessage<Document> result = aClient.sendMessageWithRetries(
                smpInfo.endpointURL,
                new ResponseHandlerXml(),
                aCallback,
                aOutgoingDumper,
                aRetryCallback
            );
            
            System.out.println();
            System.out.println("✓✓✓ SUCCESS ✓✓✓");
            System.out.println("Message sent successfully!");
            System.out.println("Message ID: " + result.getMessageID());
            System.out.println("Response: " + (result.hasResponseContent() ? "Received" : "None"));
            if (result.hasResponseContent()) {
                final String responseXml = com.helger.xml.serialize.write.XMLWriter.getNodeAsString(result.getResponseContent());
                System.out.println("Receipt verification: " + 
                    (responseXml.contains("NonRepudiationInformation") ? "SIGNED RECEIPT" : "UNSIGNED"));
            }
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
