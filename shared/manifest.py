"""Generate app-specific manifest, adaptive artwork and Android paths from XEO's original SVG."""
import sys,pathlib,xml.etree.ElementTree as ET
out=pathlib.Path(sys.argv[1])
app=sys.argv[2]
apps={'launcher':('launcher','XEO','Home'),'prism-party':('games.prismparty','Prism Party','Party'),
      'strike-club':('games.strikeclub','Strike Club','Bowling'),'hoop-rush':('games.hooprush','Hoop Rush','Hoops'),
      'sky-dash':('games.skydash','Sky Dash','Dash')}
pkg,title,cls=apps[app]
home=app=='launcher'
intent='<action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/>'
extra=('<queries><intent>'+intent+'</intent></queries>' if home else
       '<uses-permission android:name="android.permission.CAMERA"/><uses-feature android:name="android.hardware.camera.any" android:required="false"/><queries><package android:name="com.xeo.launcher"/></queries>')
alias="""<activity-alias android:name=".Desktop" android:targetActivity="com.xeo.Home" android:enabled="false" android:exported="true">
    <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.HOME"/><category android:name="android.intent.category.DEFAULT"/></intent-filter>
</activity-alias>""" if home else ''
(out/'AndroidManifest.xml').write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android"
 package="com.xeo.{pkg}" android:versionCode="1" android:versionName="0.1.0">
 <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36"/>
 {extra}
 <application android:icon="@drawable/icon" android:label="{title}" android:theme="@style/Xeo"
 android:allowBackup="false" android:hardwareAccelerated="true" android:extractNativeLibs="false">
 <activity android:name="com.xeo.{cls}" android:screenOrientation="landscape" android:exported="true" android:launchMode="singleTop">
 <intent-filter>{intent}</intent-filter>
 </activity>
 {alias}
 </application></manifest>""")
paths=[e.attrib['d'] for e in ET.parse('shared/brand/logo_white.svg').iter() if 'd' in e.attrib]
x,outer=paths[1].split('Z',1)
(out/'assets/mark').write_text('\n'.join([x+'Z',outer,paths[0],paths[2],paths[3]]))
icon=out/'res/drawable'
icon.mkdir(exist_ok=True,parents=True)
if home:
    (icon/'icon.xml').write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="96dp" android:height="96dp" android:viewportWidth="180" android:viewportHeight="180"><path android:fillColor="#6638B6" android:pathData="M0,0H180V180H0Z"/>'+''.join(f'<path android:fillType="evenOdd" android:fillColor="#FFFFFF" android:pathData="{d}"/>' for d in paths)+'</vector>')
else:
    import subprocess
    subprocess.run(['sips','-z','192','307','-c','192','192','-s','format','png',f'shared/covers/{app}.jpg','--out',str(icon/'icon.png')],check=True,stdout=subprocess.DEVNULL)
