#!/usr/bin/env python3
"""Puts Duroob's name in AARE's string files (values and values-ar).

Darb is built on AARE (https://github.com/prototux/AARE). Our copy of its two string files is
exactly "AARE's file, passed through this script", so taking a newer AARE is: copy its
values/strings.xml and values-ar/strings.xml over ours, run this script, review the diff.
Strings of our own live in strings_darb.xml, which this script never touches.

Usage: python3 tools/rename_strings.py   (from the darb folder; safe to run twice)
"""
import re
import sys
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
ENTRY = re.compile(r'(<string name="([^"]+)"[^>]*>)(.*?)(</string>)', re.S)
PLURAL_ITEM = re.compile(r'(<item\b[^>]*>)(.*?)(</item>)', re.S)

# Whole texts of our own: what the app is, with the credit AARE's licence and courtesy ask for,
# and names that must stay AARE's because they are about its own project.
OVERRIDES = {
    "values": {
        "app_name": "Duroob",
        "about_section_what_title": "What Duroob is",
        "about_text": "Duroob is a car interface that runs on your phone: your speed in the middle of the screen with the map, the player and the prayer times around it, and the Quran, podcasts, literature and radio built in. It is built on AARE, an open-source reimplementation of the phone side of Android Auto that talks to the car, draws its screen, and runs navigation, media and messaging apps. AARE\\'s authors, and everyone thanked below, made that possible.",
        "about_link_repository": "AARE",
        "about_link_issues": "AARE\\'s issues",
        "about_link_discussions": "AARE\\'s discussions",
        "about_section_thanks_title": "Thanks to the people behind AARE",
        "setup_page_about_subtitle": "What Duroob is, AARE which it is built on, and the licences",
        "setup_about_text": "Duroob %1$s, built on AARE · GPL-3.0-or-later · Not affiliated with Google. Android Auto is a trademark of Google LLC.",
        "ble_knob_hint": None,  # AARE's own knob protocol
        # Shorter than AARE's, which is cut on the car's screen with our longer name.
        "notif_assistant_cant_open": "Can\\'t open %1$s. Choose another assistant in Duroob\\'s settings",
    },
    "values-ar": {
        "app_name": "دروب",
        "about_section_what_title": "ما هو «دروب»",
        "about_text": "«دروب» واجهة للسيارة تعمل من هاتفك: عدّاد السرعة في وسط الشاشة، وحوله الخريطة والمشغّل ومواقيت الصلاة، ومعها القرآن والبودكاست والأدب والراديو. وهو مبني على مشروع AARE مفتوح المصدر، الذي يتولى جانب الهاتف من Android Auto: يتصل بالسيارة، ويرسم شاشتها، ويشغّل تطبيقات التنقّل والوسائط والرسائل. الفضل في ذلك لأصحاب AARE ولكل من شُكر أدناه.",
        "about_link_repository": "مشروع AARE",
        "about_link_issues": "بلاغات AARE",
        "about_link_discussions": "نقاشات AARE",
        "about_section_thanks_title": "شكر لمن بنوا AARE",
        "setup_page_about_subtitle": "ما هو «دروب»، ومشروع AARE الذي بُني عليه، والرخص",
        "setup_about_text": "دروب %1$s، مبني على AARE · GPL-3.0-or-later · غير مرتبط بشركة Google. وAndroid Auto علامة تجارية لشركة Google LLC.",
        "ble_knob_hint": None,
    },
}

# Slips in AARE's Arabic translation, corrected (whole phrases, so a fixed upstream is untouched).
ARABIC_FIXES = [
    ("لوحدات رأسية محددة", "لوحدات تحكم محددة"),
    ("شهادة أحدث من متقدم", "شهادة أحدث من صفحة «متقدم»"),
    ("اسم زر الخروج, شبكة", "اسم زر الخروج، شبكة"),
    ("وضعت Android", "وضع Android"),
]


def arabic(text: str) -> str:
    """AARE in an Arabic text: the bare name for a label, in guillemets inside a sentence."""
    if text == "AARE":
        return "دروب"
    if text.startswith("AARE %1$s"):
        return text.replace("AARE", "دروب", 1)
    text = re.sub(r"\b(ل|ب|ك)ـ ?AARE", r"\1ـ«دروب»", text)
    return text.replace("AARE", "«دروب»")


def english(text: str) -> str:
    return text.replace("an AARE", "a Duroob").replace("AARE", "Duroob")


def rename(folder: str) -> int:
    path = RES / folder / "strings.xml"
    source = path.read_text(encoding="utf-8")
    overrides = OVERRIDES[folder]
    convert = arabic if folder == "values-ar" else english
    seen = set()

    def entry(m: re.Match) -> str:
        name, text = m.group(2), m.group(3)
        seen.add(name)
        if name in overrides:
            own = overrides[name]
            return m.group(0) if own is None else m.group(1) + own + m.group(4)
        text = convert(text)
        if folder == "values-ar":
            for wrong, right in ARABIC_FIXES:
                text = text.replace(wrong, right)
        return m.group(1) + text + m.group(4)

    result = ENTRY.sub(entry, source)
    result = PLURAL_ITEM.sub(lambda m: m.group(1) + convert(m.group(2)) + m.group(3), result)
    missing = set(overrides) - seen
    if missing:
        sys.exit(f"{path}: AARE no longer has {sorted(missing)}: update OVERRIDES")
    path.write_text(result, encoding="utf-8")
    return sum(1 for a, b in zip(source.splitlines(), result.splitlines()) if a != b)


if __name__ == "__main__":
    for folder in ("values", "values-ar"):
        print(f"{folder}/strings.xml: {rename(folder)} lines changed")
