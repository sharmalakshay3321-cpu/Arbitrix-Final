#!/bin/bash
cd "$(dirname "$0")" || exit 1
if ! compgen -G 'lib/*.jar' > /dev/null; then
    echo 'Place MySQL Connector/J JAR in lib/ first. See README.md.'
    exit 1
fi
mkdir -p out
javac --release 17 -cp 'lib/*' -d out src/*.java || exit 1
java -cp 'out:lib/*' Main
