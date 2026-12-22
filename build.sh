#!/bin/sh
# Compiles the server and packs it (together with fastcgi-lib) into one server.jar
# Usage: sh build.sh
set -e

# fastcgi-lib.jar is not stored in the repository:
# download it from the assignment page and put it into lib/
if [ ! -f lib/fastcgi-lib.jar ]; then
    echo "lib/fastcgi-lib.jar not found: download it from the assignment page into lib/"
    exit 1
fi

rm -rf out
mkdir -p out
javac --release 11 -encoding UTF-8 -cp lib/fastcgi-lib.jar -d out src/lab2/*.java

# Put the library classes inside our jar, so only one file has to be uploaded
(cd out && jar xf ../lib/fastcgi-lib.jar com)

printf "Main-Class: lab2.Main\n" > out/MANIFEST.MF
jar cfm server.jar out/MANIFEST.MF -C out lab2 -C out com
echo "Built server.jar"
