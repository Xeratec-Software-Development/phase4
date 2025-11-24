#!/bin/bash
# Simple direct execution of Send To Domibus

export JAVA_HOME=$HOME/.sdkman/candidates/java/17.0.8-tem
export PATH=$JAVA_HOME/bin:$PATH

cd /Users/carlasiala/Documents/GitHub/phase4/phase4-cef-client

echo "Building classpath and running sender..."
echo "========================================"

# Use Maven to run with full test classpath
mvn -q test-compile
mvn -q exec:java \
    -Dexec.mainClass="com.helger.phase4.cef.SendToDomibusSimple" \
    -Dexec.classpathScope="test" \
    -Dexec.additionalClasspathElements="$JAVA_HOME/lib" \
    -Dexec.systemProperties.JAVA_TOOL_OPTIONS="-Duser.language=en -Duser.country=US"
