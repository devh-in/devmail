#!/usr/bin/env python3
"""Turn this checkout into a client's white-label build. Run in a throwaway CI checkout, then build.
  python3 branding/whitelabel.py spec.json
spec: {"domain": "xatya.com", "package": "com.xatya.mail", "app_name": "Xatya Mail",
       "website": "https://xatya.com", "google_services": "path/to/google-services.json" (optional)}
Without google_services the devh Firebase file is reused with the package swapped: the app builds,
but push needs the client's package registered in Firebase. Icons: replace branding/*.svg and the
launcher drawables by hand for now."""
import json, re, sys, shutil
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
print(f"white-label: {name} ({pkg}) for {dom}")
