#!/usr/bin/env python3
"""Menyesuaikan proyek Android hasil `npx cap add android`:
   - Picture in Picture (PiP) saat pengguna menekan Home ketika video diputar
   - Deep link login Google (com.nimeku.app://auth)
   - Izin notifikasi, ID aplikasi AdMob (ID UJI Google)
Aman dijalankan berulang kali."""
import glob, re, sys

MANIFEST = 'android/app/src/main/AndroidManifest.xml'
s = open(MANIFEST, encoding='utf-8').read()

def add_attr(tag_re, attr, val):
    global s
    m = re.search(tag_re, s)
    if m and attr not in m.group(0):
        s = s.replace(m.group(0), m.group(0)[:-1].rstrip() + f'\n            {attr}="{val}">', 1) if m.group(0).endswith('>') else s

add_attr(r'<activity[^>]*>', 'android:supportsPictureInPicture', 'true')
add_attr(r'<activity[^>]*>', 'android:resizeableActivity', 'true')

if 'com.nimeku.app' not in s.split('</activity>')[0].split('<activity', 1)[-1] or 'android:scheme="com.nimeku.app"' not in s:
    s = s.replace('</activity>', '''    <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="com.nimeku.app" android:host="auth" />
            </intent-filter>
        </activity>''', 1)

if 'POST_NOTIFICATIONS' not in s:
    s = s.replace('</manifest>', '''    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
</manifest>''', 1)

if 'com.google.android.gms.ads.APPLICATION_ID' not in s:
    s = s.replace('</application>', '''    <meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" android:value="ca-app-pub-3940256099942544~3347511713" />
    </application>''', 1)

open(MANIFEST, 'w', encoding='utf-8').write(s)

files = glob.glob('android/app/src/main/java/**/MainActivity.java', recursive=True)
if not files:
    sys.exit('MainActivity.java tidak ditemukan')
open(files[0], 'w', encoding='utf-8').write('''package com.nimeku.app;

import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.os.Build;
import android.util.Rational;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    // Masuk PiP ketika Home ditekan dan pemutar menandai window.__nkPip = true
    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= 26 && getBridge() != null) {
            getBridge().getWebView().evaluateJavascript("window.__nkPip===true", v -> {
                if ("true".equals(v)) {
                    try {
                        enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
                    } catch (Exception ignored) { }
                }
            });
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(isInPip, cfg);
        if (getBridge() != null) {
            getBridge().getWebView().evaluateJavascript("document.body.classList.toggle('in-pip'," + isInPip + ")", null);
        }
    }
}
''')
print('Patch Android selesai')
