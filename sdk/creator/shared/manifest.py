"""Generate app-specific manifest, adaptive artwork and Android paths from XEO's original SVG."""
import sys,pathlib,subprocess,xml.etree.ElementTree as ET
out=pathlib.Path(sys.argv[1])
app=sys.argv[2]
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parent))
from catalog import read_games
games=read_games()
meta=''
game=next(g for g in games if g["id"]==app)
pkg,title,cls='games.'+game["package"],game["name"],game["activity"]
for k in ("players","simultaneousPlayers","categories"):
    v=','.join(game[k]) if k=="categories" else game[k]
    meta+=f'<meta-data android:name="com.xeo.{k}" android:value="{v}"/>'
intent='<action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/>'
extra='<uses-permission android:name="com.xeo.launcher.permission.EYE"/><uses-permission android:name="android.permission.CAMERA"/><uses-feature android:name="android.hardware.camera.any" android:required="false"/><queries><package android:name="com.xeo.launcher"/></queries>'
(out/'AndroidManifest.xml').write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android"
 package="com.xeo.{pkg}" android:versionCode="3" android:versionName="0.3.0">
 <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36"/>
 {extra}
 <application android:icon="@drawable/icon" android:label="{title}" android:theme="@style/Xeo"
 android:allowBackup="false" android:hardwareAccelerated="true" android:extractNativeLibs="false">
 {meta}
 <activity android:name="com.xeo.{cls}" android:screenOrientation="landscape" android:exported="true" android:launchMode="singleTop">
 <intent-filter>{intent}</intent-filter>
 </activity>
 </application></manifest>""")
paths=[e.attrib['d'] for e in ET.parse('shared/brand/logo_white.svg').iter() if 'd' in e.attrib]
x,outer=paths[1].split('Z',1)
(out/'assets/mark').write_text('\n'.join([x+'Z',outer,paths[0],paths[2],paths[3]]))
icon=out/'res/drawable'
icon.mkdir(exist_ok=True,parents=True)
subprocess.run(["java","-Djava.awt.headless=true","shared/Icon.java",f"shared/covers/{app}.jpg",icon/"icon.png"], check=True)
