#!/bin/sh
# Usage: ciphers/test-on-android.sh
#
# Runs the tests of Aes256Gcm on Android 11 or later. Connect a phone or start an emulator first. When
# there are several, ANDROID_SERIAL names the one to use. ANDROID_HOME is the folder of the Android
# SDK, which needs the packages build-tools and platform-tools.
#
# The script needs no app. It copies one file to the device, runs it there, and deletes it.
set -eu

adb="$ANDROID_HOME/platform-tools/adb"
d8=$(ls "$ANDROID_HOME"/build-tools/*/d8 | sort -V | tail -n 1)
on_device=/data/local/tmp/eukleis-tests.jar

cd "$(dirname "$0")/.."
./gradlew --quiet :ciphers:androidTestClasses
# d8 warns about classes that only other JVMs have. The tests that call them do not run here.
"$d8" --min-api 30 --output ciphers/build/android/tests.jar ciphers/build/android/classes.jar 2> ciphers/build/android/d8.log ||
    { cat ciphers/build/android/d8.log; exit 1; }

trap '"$adb" shell rm -f $on_device' EXIT
"$adb" push ciphers/build/android/tests.jar $on_device
"$adb" shell getprop ro.build.fingerprint
package=dev.eukleis.ciphers
# The exit code is not 0 when a test fails.
"$adb" shell CLASSPATH=$on_device app_process /data/local/tmp org.junit.runner.JUnitCore \
    $package.AeadTest $package.AeadThreadsTest $package.Aes256GcmTest \
    $package.aes.AesGcmTest $package.aes.AndroidAes256GcmTest $package.aes.AndroidAesGcmTest \
    $package.aes.BufferedAndroidAesGcmTest
