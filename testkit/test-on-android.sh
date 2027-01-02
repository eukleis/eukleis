#!/bin/sh
# Usage: testkit/test-on-android.sh
#
# Runs the tests of Aes256Gcm and of SHA-256 on Android 11 or later. Connect a phone or start an
# emulator first. When there are several, ANDROID_SERIAL names the one to use. ANDROID_HOME is the
# folder of the Android SDK, which needs the packages build-tools and platform-tools.
#
# The script needs no app. It copies one file for each module to the device, runs it there, and
# deletes it.
set -eu

adb="$ANDROID_HOME/platform-tools/adb"
d8=$(ls "$ANDROID_HOME"/build-tools/*/d8 | sort -V | tail -n 1)
on_device=/data/local/tmp/eukleis-tests.jar

# run_tests <module> <class>...: the names of the classes start after the package of the module.
run_tests() {
    module=$1
    shift
    folder=$module/build/android
    # d8 warns about classes that only other JVMs have. The tests that call them do not run here.
    "$d8" --min-api 30 --output "$folder/tests.jar" "$folder/classes.jar" 2> "$folder/d8.log" ||
        { cat "$folder/d8.log"; exit 1; }
    "$adb" push "$folder/tests.jar" $on_device
    # The exit code is not 0 when a test fails.
    "$adb" shell CLASSPATH=$on_device app_process /data/local/tmp org.junit.runner.JUnitCore \
        "$(printf "dev.eukleis.$module.%s " "$@")"
}

cd "$(dirname "$0")/.."
./gradlew --quiet :ciphers:androidTestClasses :hashes:androidTestClasses

trap '"$adb" shell rm -f $on_device' EXIT
"$adb" shell getprop ro.build.fingerprint
run_tests ciphers AeadTest AeadThreadsTest Aes256GcmTest \
    aes.AesGcmTest aes.AndroidAes256GcmTest aes.AndroidAesGcmTest aes.BufferedAndroidAesGcmTest
run_tests hashes Sha256Test HmacSha256Test HkdfSha256Test \
    sha2.AndroidSha256Test sha2.BlockwiseSha256Test sha2.JdkSha256Test sha2.PlatformSha256Test
