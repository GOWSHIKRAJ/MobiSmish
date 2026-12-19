"""Cleaning applied to every message before the model sees it.

The Android app must do exactly the same in Step 4, otherwise the model gets input it was not trained
on. Links, phone numbers and long numbers are replaced by markers: the public data already hides many
of them, and the rule layer in the app judges links and senders separately.
"""
import re
import unicodedata

INVISIBLE = re.compile("[​-‏⁠﻿­]")
SPACES = re.compile(r"\s+")
EMAIL = re.compile(r"<EMAIL_ADDRESS>|[\w.+-]+@[\w-]+(?:\.[\w-]+)+")
TLDS = (
    "com|in|org|net|co|io|me|ly|gl|gd|gy|to|xyz|top|click|icu|vip|cc|buzz|live|online|site|"
    "shop|store|club|info|link|work|life|fun|win|pw|tk|ml|ga|cf|gq|app|dev|bank|sbi"
)
URL = re.compile(
    r"<URL>|(?:[hH][tT][tT][pP][sS]?://|[wW][wW][wW]\.)[^\s<>\"']+"
    r"|(?<![@\w.-])(?:[A-Za-z0-9-]+\.)+(?:" + TLDS + r")(?![\w-])(?:/[^\s<>\"']*)?"
)
PHONE = re.compile(r"<PHONE_NUMBER>|(?<![0-9])\+?[0-9](?:[ -]?[0-9]){9,13}(?![0-9])")
NUMBER = re.compile(r"<NUMBER>|(?<![0-9])[0-9]{5,}(?![0-9])")


def clean(text):
    text = unicodedata.normalize("NFKC", text)
    text = INVISIBLE.sub("", text)
    text = EMAIL.sub(" <email> ", text)
    text = URL.sub(" <url> ", text)
    text = PHONE.sub(" <phone> ", text)
    text = NUMBER.sub(" <number> ", text)
    return SPACES.sub(" ", text).strip()


if __name__ == "__main__":
    examples = {
        "Update KYC: http://sbi-kyc.xyz/a?b=1 now": "Update KYC: <url> now",
        "Call +91 98765 43210 or 9876543210.": "Call <phone> or <phone> .",
        "123456 is your OTP for Rs 999": "<number> is your OTP for Rs 999",
        "see bit.ly/ab, mail a.b@c.com": "see <url> mail <email>",
        "<PHONE_NUMBER> MSG: visit <URL>": "<phone> MSG: visit <url>",
        "acc​ount bl​ocked": "account blocked",
        "உங்கள் OTP 123456": "உங்கள் OTP <number>",
    }
    for source, expected in examples.items():
        assert clean(source) == expected, (source, clean(source), expected)
        assert clean(clean(source)) == clean(source), source
    print("cleaning checks passed")
