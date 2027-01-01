set -euo pipefail
# WARNING: hand-rolled packaging produced APKs that crash on launch
# (incomplete library R classes / dependency versions / META-INF services).
# Use the Gradle build (./gradlew assembleDebug) instead; kept for reference.
export JAVA_HOME=~/workspace/tools/jdk17
export PATH=$JAVA_HOME/bin:$PATH
REPO=~/workspace/projects/CloudflareSpeedTestApp
SDK=~/workspace/tools/android-sdk
BT=$SDK/build-tools/35.0.0
JAVA=~/workspace/tools/jdk17/bin/java
JAVAC=~/workspace/tools/jdk17/bin/javac
KEYTOOL=~/workspace/tools/jdk17/bin/keytool
W=/tmp/cfst-build/work; rm -rf $W; mkdir -p $W/aar $W/compiled $W/classes $W/test-classes $W/dex
cd /tmp/cfst-build/deps
curl -sfL https://dl.google.com/dl/android/maven2/androidx/fragment/fragment/1.5.4/fragment-1.5.4.aar -o upgrade-fragment-1.5.4.aar
# collection 1.4.2 plain jar is KMP metadata only; the JVM classes live in collection-jvm
curl -sfL https://dl.google.com/dl/android/maven2/androidx/collection/collection-jvm/1.4.2/collection-jvm-1.4.2.jar -o upgrade-collection-jvm-1.4.2.jar
rm -f upgrade-fragment-1.6.2.aar
# select artifacts: all aar/jar except superseded + test-only
python3 - <<'PY'
import pathlib,shutil
deps=pathlib.Path('/tmp/cfst-build/deps'); out=pathlib.Path('/tmp/cfst-build/work/selected'); out.mkdir(exist_ok=True)
skip=('androidx.core-core-1.6.0','androidx.collection-collection-1.0.0','androidx.annotation-annotation-1.2.0',
'androidx.lifecycle-lifecycle-runtime-2.0.0','androidx.lifecycle-lifecycle-common-2.0.0','androidx.fragment-fragment-1.2.5','androidx.customview-customview-1.0.0','upgrade-annotation-1.8.2','upgrade-collection-1.4.2','kotlin-stdlib-jdk7','kotlin-stdlib-jdk8','kotlin-stdlib-common',
'junit-','org.hamcrest')
for f in sorted(deps.iterdir()):
    if f.suffix in ('.aar','.jar') and not any(x in f.name for x in skip):
        shutil.copy(f,out/f.name)
print('\n'.join(sorted(p.name for p in out.iterdir())))
PY
# explode AARs
for aar in $W/selected/*.aar; do n=$(basename $aar .aar); mkdir -p $W/aar/$n; (cd $W/aar/$n && unzip -qo $aar); done
# compile resources: app + each aar res
$BT/aapt2 compile --dir $REPO/app/src/main/res -o $W/compiled/app.zip
RES=()
for d in $W/aar/*/res; do n=$(basename $(dirname $d)); if [ -n "$(ls -A $d 2>/dev/null)" ]; then $BT/aapt2 compile --dir $d -o $W/compiled/$n.zip; RES+=($W/compiled/$n.zip); fi; done
RES=($W/compiled/app.zip)
for z in $W/compiled/*.zip; do case "$z" in *app.zip) ;; *) RES+=(-R $z);; esac; done
# link
sed 's|<manifest |<manifest package="com.cfst.mobile" |' $REPO/app/src/main/AndroidManifest.xml > $W/AndroidManifest.xml

# merge library manifest application children (providers etc.), like AGP
python3 - <<'PYEOF'
import pathlib, xml.etree.ElementTree as ET, copy
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
ET.register_namespace('tools','http://schemas.android.com/tools')
A='{http://schemas.android.com/apk/res/android}'
tree=ET.parse('/tmp/cfst-build/work/AndroidManifest.xml'); root=tree.getroot()
app=root.find('application'); seen=set()
for m in sorted(pathlib.Path('/tmp/cfst-build/work/aar').glob('*/AndroidManifest.xml')):
    try: lib=ET.parse(m).getroot()
    except Exception: continue
    la=lib.find('application')
    if la is None: continue
    for child in la:
        name=child.get(A+'name','')
        key=(child.tag,name)
        if key in seen: continue
        seen.add(key); el=copy.deepcopy(child)
        for e in el.iter():
            for k,v in list(e.attrib.items()):
                e.set(k,v.replace('${applicationId}','com.cfst.mobile'))
        app.append(el); print('merged',m.parent.name,child.tag,name)
tree.write('/tmp/cfst-build/work/AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
PYEOF
# Generate R.java for every library package whose code references its own R
# (AGP does this; plain aapt2 only emits the app package, which crashes at
# runtime with NoClassDefFoundError: com/google/android/material/R$attr).
EXTRA_PKGS=androidx.activity:androidx.appcompat:androidx.appcompat.resources:androidx.cardview:androidx.constraintlayout.widget:androidx.coordinatorlayout:androidx.core:androidx.customview.poolingcontainer:androidx.drawerlayout:androidx.fragment:androidx.lifecycle.runtime:androidx.lifecycle.viewmodel:androidx.recyclerview:androidx.savedstate:androidx.startup:androidx.transition:androidx.viewpager2:com.google.android.material
$BT/aapt2 link -o $W/base.apk -I $SDK/platforms/android-35/android.jar \
  --manifest $W/AndroidManifest.xml \
  --java $W/gen --extra-packages $EXTRA_PKGS --min-sdk-version 26 --target-sdk-version 35 \
  --version-code 2 --version-name 1.0.1 "${RES[@]}" --auto-add-overlay
echo "aapt2 link ok"; ls -lh $W/base.apk; find $W/gen -name "*.java"
# classpath
CP=$SDK/platforms/android-35/android.jar
for j in $W/selected/*.jar; do CP=$CP:$j; done
for j in $W/aar/*/classes.jar; do CP=$CP:$j; done
for j in $W/aar/*/libs/*.jar; do [ -e "$j" ] && CP=$CP:$j; done
echo $CP > $W/cp.txt
find $REPO/app/src/main/java $W/gen -name "*.java" > $W/sources.txt
$JAVAC -encoding UTF-8 -source 17 -target 17 -cp $CP -d $W/classes @$W/sources.txt
echo "javac main ok"
# unit tests (pure JVM classes + junit)
JUNIT=$(ls /tmp/cfst-build/deps/junit-*.jar); HAM=$(ls /tmp/cfst-build/deps/org.hamcrest-*.jar)
$JAVAC -encoding UTF-8 -cp $W/classes:$JUNIT:$HAM -d $W/test-classes $REPO/app/src/test/java/com/cfst/mobile/CfstLogicTest.java
$JAVA -cp $W/classes:$W/test-classes:$JUNIT:$HAM org.junit.runner.JUnitCore com.cfst.mobile.CfstLogicTest
# dex all classes + dep jars (exclude annotation-only? include all, d8 handles)
JARS=()
for j in $W/selected/*.jar; do JARS+=($j); done
for j in $W/aar/*/classes.jar; do JARS+=($j); done
for j in $W/aar/*/libs/*.jar; do [ -e "$j" ] && JARS+=($j); done
mapfile -t CLASSFILES < <(find $W/classes -name "*.class")
$BT/d8 --min-api 26 --lib $SDK/platforms/android-35/android.jar --output $W/dex "${CLASSFILES[@]}" "${JARS[@]}" 2>$W/d8.log || { tail -n 50 $W/d8.log; exit 1; }
tail -n 5 $W/d8.log; ls -lh $W/dex
# assemble apk: base + dex + aar assets/jni? (none expected) 
cd $W && cp base.apk unsigned.apk && zip -q unsigned.apk -j dex/classes*.dex
for d in $W/aar/*/assets; do if [ -d "$d" ] && [ -n "$(ls -A $d)" ]; then echo "assets in $d"; (cd $(dirname $d) && zip -qr $W/unsigned.apk assets); fi; done
$BT/zipalign -f -p 4 $W/unsigned.apk $W/aligned.apk
KS=/tmp/cfst-build/debug.keystore
if [ ! -f $KS ]; then $KEYTOOL -genkeypair -keystore $KS -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1; fi
OUT=~/workspace/proactivity/cf-app-optimize/CloudflareSpeedTestApp-debug.apk
$BT/apksigner sign --ks $KS --ks-pass pass:android --key-pass pass:android --out $OUT $W/aligned.apk
$BT/apksigner verify --verbose --print-certs $OUT
$BT/aapt2 dump badging $OUT > /tmp/cfst-build/badging.txt; head -n 8 /tmp/cfst-build/badging.txt
ls -lh $OUT; sha256sum $OUT
