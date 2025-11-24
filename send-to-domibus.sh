#!/bin/bash
# Send AS4 message to Domibus using Phase4 client

export JAVA_HOME=$HOME/.sdkman/candidates/java/17.0.8-tem

# Ensure we're in the right directory
cd /Users/carlasiala/Documents/GitHub/phase4

# Choose which version to run
SENDER_CLASS="${1:-SendToDomibusSimple}"

if [ "$SENDER_CLASS" != "SendToDomibusSimple" ] && [ "$SENDER_CLASS" != "SendToDomibusCEF" ]; then
    echo "Usage: $0 [SendToDomibusSimple|SendToDomibusCEF]"
    echo "  SendToDomibusSimple - Simple test message (recommended for first test)"
    echo "  SendToDomibusCEF    - UBL Invoice with DBNAlliance schema"
    echo ""
    echo "Defaulting to SendToDomibusSimple..."
    SENDER_CLASS="SendToDomibusSimple"
fi

echo "Running ${SENDER_CLASS} via Maven..."
echo "==============================================="

# Run using Maven exec plugin (includes all dependencies)
cd phase4-cef-client
mvn -q test-compile exec:java \
    -Dexec.mainClass="com.helger.phase4.cef.${SENDER_CLASS}" \
    -Dexec.classpathScope="test" \
    -Dexec.cleanupDaemonThreads=false
