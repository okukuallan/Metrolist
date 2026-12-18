#!/bin/sh
# Xcode Cloud runs this right after cloning the repository.
# The "Build Kotlin" phase in iosApp.xcodeproj runs Gradle, which needs:
#   - JDK 25 (25.0.5.1 or newer, enforced by build.gradle.kts)
#   - an Android SDK folder, because :shared also configures its Android target
# Xcode Cloud images have neither, so this installs them and writes ~/.metrolist-ci-env,
# which the build phase sources before calling ./gradlew.
set -eu

repo="${CI_PRIMARY_REPOSITORY_PATH:-$(cd "$(dirname "$0")/../.." && pwd)}"
tools="$HOME/metrolist-ci"
mkdir -p "$tools"

case "$(uname -m)" in
  arm64) jdk_arch=aarch64 ;;
  *) jdk_arch=x64 ;;
esac

echo "Installing Temurin JDK 25 ($jdk_arch)..."
curl -fsSL --retry 3 \
  "https://api.adoptium.net/v3/binary/latest/25/ga/mac/$jdk_arch/jdk/hotspot/normal/eclipse" \
  -o "$tools/jdk.tar.gz"
rm -rf "$tools/jdk"
mkdir -p "$tools/jdk"
tar -xzf "$tools/jdk.tar.gz" -C "$tools/jdk" --strip-components=1
java_home="$tools/jdk/Contents/Home"
"$java_home/bin/java" -version

# Android Gradle Plugin downloads the platform it needs itself once the SDK licence is accepted.
android_sdk="$tools/android-sdk"
mkdir -p "$android_sdk/licenses"
printf '\n24333f8a63b6825ea9c5514f83c2829b004d1fee' > "$android_sdk/licenses/android-sdk-license"
printf 'sdk.dir=%s\n' "$android_sdk" > "$repo/local.properties"

cat > "$HOME/.metrolist-ci-env" <<ENV
export JAVA_HOME="$java_home"
export PATH="$java_home/bin:\$PATH"
export ANDROID_HOME="$android_sdk"
export GRADLE_OPTS="-Dorg.gradle.jvmargs=-XX:MaxRAMPercentage=60.0 -Dkotlin.daemon.jvm.options=-XX:MaxRAMPercentage=60.0"
ENV
echo "Wrote $HOME/.metrolist-ci-env"
