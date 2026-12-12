#!/usr/bin/env python3
"""Turn this checkout into a client's white-label build. Run in a throwaway CI checkout, then build.
  python3 branding/whitelabel.py spec.json
spec: {"domain": "xatya.com", "package": "com.xatya.mail", "app_name": "Xatya Mail",
       "website": "https://xatya.com", "google_services": "path/to/google-services.json" (optional),
       "icon": "logo.png or .svg, square, transparent background" (optional),
       "background": "#0f766e" (optional, the launcher icon's background colour)}
Without google_services the devh Firebase file is reused with the package swapped: the app builds,
but push needs the client's package registered in Firebase. Needs ImageMagick (`magick`) for icons."""
import json, re, sys, shutil, subprocess
s = json.load(open(sys.argv[1]))
dom, pkg, name = s["domain"].lower(), s["package"], s["app_name"]
web = s.get("website") or f"https://{dom}"
assert re.fullmatch(r"[a-z0-9.-]+\.[a-z]{2,}", dom) and re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", pkg)
def sub(p, a, b, regex=False):
    t = open(p).read(); n = re.sub(a, b, t) if regex else t.replace(a, b)
    assert n != t, (p, a); open(p, "w").write(n)
B = "core/model/src/main/java/in/devh/mail/core/model/Brand.kt"
sub(B, r'const val DOMAIN = "[^"]*"', f'const val DOMAIN = "{dom}"', True)
sub(B, r'const val APP_NAME = "[^"]*"', f'const val APP_NAME = {json.dumps(name)}', True)
sub(B, r'const val WEBSITE = "[^"]*"', f'const val WEBSITE = "{web}"', True)
sub("app/build.gradle.kts", 'applicationId = "in.devh.mail"', f'applicationId = "{pkg}"')
sub("app/src/main/res/values/strings.xml", r'<string name="app_name">[^<]*</string>',
    f'<string name="app_name">{name.replace("&", "&amp;").replace("<", "&lt;")}</string>', True)
sub("app/src/main/res/xml/shortcuts.xml", 'docs.devh.in', f'docs.{dom}')
sub("app/src/main/res/xml/shortcuts.xml", 'android:targetPackage="in.devh.mail"', f'android:targetPackage="{pkg}"')
if s.get("google_services"):
    shutil.copy(s["google_services"], "app/google-services.json")
else:
    sub("app/google-services.json", '"package_name": "in.devh.mail"', f'"package_name": "{pkg}"')
R = "app/src/main/res"
if s.get("background"):
    bg = s["background"]
    assert re.fullmatch(r"#[0-9a-fA-F]{6}", bg), "background must be #rrggbb"
    open(f"{R}/drawable/ic_launcher_background.xml", "w").write(
        '<?xml version="1.0" encoding="utf-8"?>\n<shape xmlns:android="http://schemas.android.com/apk/res/android" '
        f'android:shape="rectangle">\n    <solid android:color="#FF{bg[1:]}" />\n</shape>\n')
if s.get("icon"):
    def magick(*a): subprocess.run(["magick", *a], check=True)
    # Adaptive icon: 108dp canvas, the logo inside the 66dp safe zone.
    magick("-background", "none", "-density", "600", s["icon"], "-resize", "288x288", "-gravity", "center",
           "-extent", "432x432", f"{R}/drawable-nodpi/ic_launcher_foreground.png")
    for d, px in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
        magick(f"{R}/drawable-nodpi/ic_launcher_foreground.png", "-resize", f"{px}x{px}", "-alpha", "extract",
               "-background", "white", "-alpha", "shape", f"{R}/drawable-{d}/ic_launcher_monochrome.png")
print(f"white-label: {name} ({pkg}) for {dom}")
