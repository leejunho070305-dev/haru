set -eo pipefail
cd "$(dirname "$0")"; : "${HARU_KS_PASS:?서명키 비밀번호가 필요해요}"; export JAVA_TOOL_OPTIONS=; SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf gen cls build; mkdir -p gen cls build
aapt package -f -m -J gen -M AndroidManifest.xml -S res -A assets -I $SDK -F build/a.apk -0 woff2
javac -nowarn -source 8 -target 8 -bootclasspath $SDK -encoding UTF-8 -d cls gen/kr/haru/diary/R.java src/kr/haru/diary/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex cls
(cd build && aapt add a.apk classes.dex >/dev/null)
zipalign -f -p 4 build/a.apk build/b.apk
[ -f haru.keystore ] || keytool -genkeypair -keystore haru.keystore -storepass "$HARU_KS_PASS" -keypass "$HARU_KS_PASS" -alias haru -keyalg RSA -keysize 2048 -validity 20000 -dname "CN=Haru"
apksigner sign --ks haru.keystore --ks-pass env:HARU_KS_PASS --min-sdk-version 26 --v4-signing-enabled false --out out/haru.apk build/b.apk
apksigner verify --verbose --min-sdk-version 26 out/haru.apk | head -6
aapt dump badging out/haru.apk | head -12; ls -la out
