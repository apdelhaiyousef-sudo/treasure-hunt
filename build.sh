#!/bin/bash
# Builds Treasure Hunt for Android with the Android build tools directly, no Gradle.
set -e
export PATH=$HOME/jdk/bin:$PATH
SDK=$HOME/android/sdk/android-34/android.jar
BT=$HOME/android/dl/android-14
P=$HOME/proj/treasurehunt
OUT=$P/out
rm -rf $OUT/gen $OUT/classes $OUT/dex $OUT/*.apk $OUT/*.zip $OUT/*.jar
mkdir -p $OUT/gen $OUT/classes $OUT/dex

$BT/aapt2 compile --dir $P/res -o $OUT/res.zip
$BT/aapt2 link -o $OUT/base.apk -I $SDK \
    --manifest $P/AndroidManifest.xml \
    --java $OUT/gen -A $P/assets $OUT/res.zip \
    --min-sdk-version 21 --target-sdk-version 34 \
    --version-code 1 --version-name 1.0

javac -source 1.8 -target 1.8 -bootclasspath $SDK -classpath $OUT/gen -d $OUT/classes \
    $(find $P/src $OUT/gen -name '*.java') 2> $OUT/javac.log || { cat $OUT/javac.log; exit 1; }
grep -v 'bootstrap class path' $OUT/javac.log || true

cd $OUT/classes && jar cf $OUT/app.jar . && cd $P
$BT/d8 --release --min-api 21 --lib $SDK --output $OUT/dex $OUT/app.jar

cp $OUT/base.apk $OUT/unsigned.apk
cd $OUT/dex && zip -q -X $OUT/unsigned.apk classes.dex && cd $P
$BT/zipalign -p -f 4 $OUT/unsigned.apk $OUT/aligned.apk
echo "unsigned build ok: $(ls -l $OUT/aligned.apk | awk '{print $5}') bytes"
