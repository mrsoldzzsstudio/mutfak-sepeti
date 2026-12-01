#!/usr/bin/env python3
"""
Replaces placeholder legal URLs, support email, and KVKK data controller name across the repo
before hosting docs/legal/ on GitHub Pages and building the first Play Console release.

Usage:
  python3 tools/configure_release_urls.py \
    --base-url "https://<github-user>.github.io/<repo>" \
    --email "real-support@example.com" \
    --controller "Ad Soyad / Şirket Adı"
"""
from __future__ import annotations

import argparse
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def replace_file(rel: str, fn) -> None:
    p = ROOT / rel
    old = p.read_text(encoding="utf-8")
    new = fn(old)
    if new != old:
        p.write_text(new, encoding="utf-8")
        print(f"updated {rel}")
    else:
        print(f"unchanged {rel}")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--base-url", required=True, help="Public HTTPS base URL where docs/legal/ is hosted (no trailing slash)")
    ap.add_argument("--email", required=True, help="Real support & KVKK contact email")
    ap.add_argument("--controller", default=None, help="Optional KVKK Data Controller name (e.g. your full name or company)")
    args = ap.parse_args()

    base = args.base_url.rstrip("/")
    email = args.email.strip()
    privacy_url = f"{base}/gizlilik-politikasi.html"
    terms_url = f"{base}/kullanim-kosullari.html"
    delete_url = f"{base}/veri-silme.html"

    # 1. In-app LegalLinks
    replace_file(
        "core/model/src/main/kotlin/com/mutfaksepeti/core/model/Subscription.kt",
        lambda s: re.sub(
            r'const val PRIVACY_POLICY_URL = ".*?"', f'const val PRIVACY_POLICY_URL = "{privacy_url}"',
            re.sub(
                r'const val TERMS_URL = ".*?"', f'const val TERMS_URL = "{terms_url}"',
                re.sub(r'const val DATA_DELETION_URL = ".*?"', f'const val DATA_DELETION_URL = "{delete_url}"', s),
            ),
        ),
    )

    # 2. WhatsApp share URL -> direct Google Play Store listing URL (works without a custom redirect domain)
    replace_file(
        "core/domain/src/main/kotlin/com/mutfaksepeti/core/domain/share/WhatsAppListFormatter.kt",
        lambda s: re.sub(
            r'const val SHARE_URL = ".*?"',
            'const val SHARE_URL = "https://play.google.com/store/apps/details?id=com.mutfaksepeti.app"',
            s,
        ),
    )

    # 3. Legal HTML pages
    for rel in ("docs/legal/gizlilik-politikasi.html", "docs/legal/kullanim-kosullari.html", "docs/legal/veri-silme.html"):
        def update_html(s: str) -> str:
            s = s.replace("destek@mutfaksepeti.com", email)
            s = s.replace(" (yayın öncesinde kendi resmi e-posta adresinizle güncelleyiniz)", "")
            if args.controller:
                s = s.replace(
                    "<strong>Mutfak Sepeti</strong> geliştiricisidir.",
                    f"<strong>{args.controller}</strong> (Mutfak Sepeti).",
                )
            return s
        replace_file(rel, update_html)

    # 4. Play Store docs & Supabase site_url
    replace_file(
        "docs/play-store/store_listing_tr.md",
        lambda s: s
            .replace("https://mutfaksepeti.com/gizlilik-politikasi", privacy_url)
            .replace("https://mutfaksepeti.com/veri-silme", delete_url),
    )
    replace_file(
        "docs/play-store/data_safety_checklist.md",
        lambda s: s
            .replace("https://mutfaksepeti.com/veri-silme", delete_url)
            .replace("on `mutfaksepeti.com`", f"at `{base}`"),
    )
    replace_file(
        "supabase/config.toml",
        lambda s: re.sub(r'site_url = ".*?"', f'site_url = "{base}"', s),
    )
    print("Done. Run ./gradlew test to verify.")


if __name__ == "__main__":
    main()
