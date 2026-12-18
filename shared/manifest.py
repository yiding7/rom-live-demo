"""Generate app-specific manifest, adaptive artwork and Android paths from XEO's original SVG."""
import sys,pathlib,xml.etree.ElementTree as ET
out=pathlib.Path(sys.argv[1])
app=sys.argv[2]
import json, shutil
from catalog import read_games, board_package, CATEGORIES
games=read_games()
home=app=='launcher'
tracked='--tracked' in sys.argv[3:]
version,code='0.3.0',3
network=''
meta=''
if home:
    pkg,title,cls='launcher','XEO','Home'
    fields={'GAMES':'name','PACKAGES':'package','ICONS':'icon'}
    with (out/'Catalog.java').open('w') as java:
        print('package com.xeo; final class Catalog {',file=java)
        for label,key in fields.items():
            values=','.join(json.dumps(game[key]) for game in games)
            print('static final String[] '+label+'={'+values+'};',file=java)
        variants=','.join(json.dumps(bool(g.get("trackedBuild"))) for g in games)
        print('static final boolean[] TRACKED={'+variants+'};',file=java)
        board=','.join(json.dumps(board_package(g) if g.get("boardBuild") else None) for g in games)
        print('static final String[] BOARD_PACKAGES={'+board+'};',file=java)
        holders=','.join(json.dumps(g.get("rightsHolder","")) for g in games)
        print('static final String[] HOLDERS={'+holders+'};',file=java)
        masks=[]
        tags=[]
        for game in games:
            masks.append(str(sum(1<<(CATEGORIES.index(cat)+1) for cat in game['categories'])))
            total=game['players']
            tag='1 PLAYER' if total==1 else f"1–{total} PLAYERS"
            if total>1 and game['simultaneousPlayers']==1:tag+='  ·  TURNS'
            tags.append(json.dumps(' + '.join(game['categories']).upper()+'    /    '+tag))
            shutil.copyfile('shared/covers/'+game['icon'],out/'assets'/game['icon'])
        print('static final String[] TAGS={'+','.join(tags)+'};',file=java)
        print('static final int[] TYPE={'+','.join(masks)+'};}',file=java)
else:
    game=next(g for g in games if g["id"]==app)
    pkg,title,cls='games.'+game["package"],game["name"],game["activity"]
    if '--board' in sys.argv[3:]:
        assert game.get("boardBuild")
        pkg=board_package(game).removeprefix("com.xeo.")
        title+=" (Board)"
        if app=="super-me":
            version,code="0.3.1",4
    if tracked:
        # LIVE is a separate package with its own upgrade path, independent of the signed input.
        if app=="juggle-pop":
            version,code="0.9.0",9
        elif app=="radio-fit":
            version,code="0.6.0",6
        pkg+=".tracked"
        title+=" (Live)"
        if app=="radio-fit":
            network='android:usesCleartextTraffic="true"'
    for k in ("players","simultaneousPlayers","categories"):
        v=','.join(game[k]) if k=="categories" else game[k]
        meta+=f'<meta-data android:name="com.xeo.{k}" android:value="{v}"/>'
intent='<action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/>'
extra=('<queries><intent>'+intent+'</intent></queries>' if home else
       '<uses-permission android:name="android.permission.CAMERA"/><uses-feature android:name="android.hardware.camera.any" android:required="false"/><queries><package android:name="com.xeo.launcher"/></queries>')
eye_permission="com.xeo.launcher.permission.EYE"
service=""
if home:
    extra+=f'<permission android:name="{eye_permission}" android:protectionLevel="signature"/><uses-feature android:name="android.hardware.usb.host" android:required="false"/>'
    service=f'<service android:name="com.xeo.EyeService" android:exported="true" android:permission="{eye_permission}"/>'
elif app!='half-duel':
    extra+=f'<uses-permission android:name="{eye_permission}"/>'
if network:extra+='<uses-permission android:name="android.permission.INTERNET"/>'
alias="""<activity-alias android:name=".Desktop" android:targetActivity="com.xeo.Home" android:enabled="false" android:exported="true">
    <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.HOME"/><category android:name="android.intent.category.DEFAULT"/></intent-filter>
</activity-alias>""" if home else ''
(out/'AndroidManifest.xml').write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android"
 package="com.xeo.{pkg}" android:versionCode="{code}" android:versionName="{version}">
 <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36"/>
 {extra}
 <application {network} android:icon="@drawable/icon" android:label="{title}" android:theme="@style/Xeo"
 android:allowBackup="false" android:hardwareAccelerated="true" android:extractNativeLibs="false">
 {meta}{service}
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
    subprocess.run(['sips','-c','720','720','-z','192','192','-s','format','png',f'shared/covers/{app}.jpg','--out',str(icon/'icon.png')],check=True,stdout=subprocess.DEVNULL)
