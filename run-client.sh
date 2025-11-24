#!/bin/bash

# Simple script to compile and run the AS4 client

export JAVA_HOME=$HOME/.sdkman/candidates/java/17.0.8-tem

# Get all JAR files from phase4-lib
CLASSPATH="."
for jar in phase4-lib/target/*.jar phase4-lib/target/lib/*.jar; do
    if [ -f "$jar" ]; then
        CLASSPATH="$CLASSPATH:$jar"
    fi
done

echo "Compiling SimpleAS4Client.java..."
javac -cp "$CLASSPATH" SimpleAS4Client.java

if [ $? -eq 0 ]; then
    echo ""
    echo "Running AS4 client..."
    echo "-----------------------------------"
    java -cp "$CLASSPATH" SimpleAS4Client
else
    echo "Compilation failed!"
    exit 1
fi
