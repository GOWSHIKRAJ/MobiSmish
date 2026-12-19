# MobiSmish – side-by-side demo script

This demo shows what a normal SMS app does with scam messages, and what MobiSmish does
with the same messages.

## What you need

| Phone | Who | App |
|---|---|---|
| **Phone A** | You | MobiSmish 1.1, set as the default SMS app |
| **Phone B** | Your friend | Their normal SMS app (Google Messages, OPPO, Samsung…) |
| **Sender 1** | Teammate 1 | Any SMS app; sends the messages |
| **Sender 2** | Teammate 2 | Any SMS app; sends the Indian-language scams |

Sender 1 sends every message **twice**: once to Phone A and once to Phone B. Sender 2
does the same.

### Before the demo (day before)
1. **Don't save** Sender 1's or Sender 2's numbers as contacts on Phone A or Phone B.
   MobiSmish trusts contacts and never quarantines them.
2. Copy the test messages below into a note on each sender phone, so they can be pasted quickly.
3. **Do a full practice run.** Phone B's app may also catch some messages. Write down what
   really happens and use those real results. Don't guess.
4. On Phone A, clear the quarantine and old test messages after the practice.
5. Charge every phone and check that each has SMS balance.

### Safety
- Every link below ends in **`.test`**. This ending is reserved and can never be a real
  website, so tapping it by mistake opens nothing.
- Still, tell everyone: **don't tap any link** in these messages.
- MobiSmish never makes links clickable, so on Phone A they can't be tapped at all.

### Note on speed
The AI model loads when a message arrives after more than a minute of quiet, which
takes about **2–3 seconds**. Messages that follow it are checked in about **0.1–0.3 seconds**.
The time shown in "Why was this flagged?" includes everything. Explain this if asked; it
is honest and expected.

---

## Round 1 – a normal message and a doubtful one (Sender 1)

**Message 1 – safe**
```
Hi, are we still meeting for lunch today?
```

**Message 2 – suspicious**
```
Your parcel could not be delivered. Reply with a convenient time.
```

| | Phone B (normal app) | Phone A (MobiSmish) |
|---|---|---|
| Message 1 | Inbox | Inbox |
| Message 2 | Inbox, no warning | Inbox **with a yellow "Suspicious" warning**. Tap **Why was this flagged?** to show the reasons and the check time. |

**Say:** "MobiSmish has three levels, not only spam and not spam. When it is unsure, it
warns but does not hide the message."

---

## Round 2 – an English bank scam (Sender 1)

**Message 3**
```
Dear SBI user, your YONO account will be blocked today. Update your PAN card: http://sbi-kyc-update.test/login
```

| Phone B | Phone A |
|---|---|
| Usually arrives in the inbox like any SMS | **Not in the inbox.** Goes to **Quarantine** with a quiet notification. |

On Phone A:
1. Open **Quarantine** (shield icon at the top).
2. Show the **red marked words and link** inside the message.
3. Tap **Why was this flagged?** Show:
   - the fake bank link (looks like SBI, but isn't SBI's website)
   - the account threat
   - the AI model's result
   - "Checked on this phone in … seconds, without internet"

**Say:** "This was checked on the phone itself. There is no internet permission in the
app at all, so no message ever leaves the phone."

**Tip:** turn on **Airplane mode + Wi-Fi off** after the message arrives, then open the
Why sheet again. It still works, which proves it's offline. (SMS itself needs the
mobile network, so turn Airplane mode off again before the next message.)

---

## Round 3 – scam number memory (Sender 1) – NEW

**Message 4** (harmless text, same sender as the scam)
```
Hi, did you get my message?
```

| Phone B | Phone A |
|---|---|
| Inbox – the scammer gets a second chance | **Quarantine.** First reason: "This sender sent you a scam before". |

**Say:** "Normal apps judge each message on its own. MobiSmish remembers that this
number already sent a scam, so the scammer's next message is hidden even if it looks
harmless. If we made a mistake, tapping **Restore** tells MobiSmish to forget the number."

Then on Phone A, open Sender 1's conversation in the inbox (from Round 1). Show the
**red banner**: "This sender sent you a scam before. Don't reply, share codes or send money."

---

## Round 4 – Indian languages (Sender 2)

Send these from **Sender 2**, one by one, to both phones.

**Message 5 – Tamil**
```
உங்கள் வங்கி கணக்கு இன்று முடக்கப்படும். உடனே KYC புதுப்பிக்கவும் http://kyc-update.test/ta
```

**Message 6 – Hindi**
```
प्रिय ग्राहक, आपका बैंक खाता आज बंद हो जाएगा। तुरंत केवाईसी अपडेट करें http://kyc-update.test/hi
```

**Message 7 – Tanglish (Tamil in English letters)**
```
Ungal bank account block aagidum, udane KYC update pannunga http://kyc-update.test/tg
```

| Phone B | Phone A |
|---|---|
| Usually inbox | Quarantine, with reasons **in the language chosen in Settings** |

Message 5 is the first scam from Sender 2, so it is caught only by its words, link and the
AI model. Messages 6 and 7 also show "sent you a scam before"; point at the **other reasons**
in the list to show the language detection still worked.

Optional: on Phone A, **Settings → Language → தமிழ்**, then open "Why was this flagged?" again.

---

## Round 5 – OTP and money guard – NEW

This protects the user while **sending**, which normal SMS apps don't do.

On Phone A:
1. Tap **+** (new message) and type **Phone B's number**. It must not be saved as a contact.
2. Type:
   ```
   482913
   ```
3. Tap **Send**.

**Result:** MobiSmish stops and asks: **"Sending a code or password?"** Tap **Don't send**.

Try once more with:
```
I will transfer ₹5000 to your UPI now
```
**Result:** "Is this about money?"

Also try sending anything to Sender 1 (the scammer). The warning says
**"This sender scammed you before"**.

| Phone B (normal app) | Phone A |
|---|---|
| Sends straight away | Asks first. The safe button "Don't send" is the main one. |

**Say:** "Every SMS scam ends with the victim sending something: an OTP, a PIN or money.
MobiSmish checks that moment too."

---

## Round 6 – a WhatsApp scam

1. On Phone A, have someone send this on **WhatsApp**:
   ```
   Part time job available, earn 3000 per day from your phone. Contact on Telegram
   ```
2. Long-press the message → **Share** (or ⋮ → Share) → **MobiSmish**.
3. MobiSmish shows the result, the marked words, the reasons and the check time.

| Phone B | Phone A |
|---|---|
| The SMS app can't check WhatsApp messages | Checks any text shared from any app. Nothing is saved. |

---

## Round 7 – help

In any "Why was this flagged?" sheet, show the **Call 1930** button
(the national cyber-crime helpline). It opens the dialler; it doesn't call by itself.

---

## Result table (fill in during the practice run)

| # | Message | Phone B (normal app) | Phone A (MobiSmish) | Time shown |
|---|---|---|---|---|
| 1 | Lunch | | Inbox | – |
| 2 | Parcel | | Inbox + warning | |
| 3 | SBI scam | | Quarantine | |
| 4 | "Did you get my message?" | | Quarantine (memory) | |
| 5 | Tamil scam | | Quarantine | |
| 6 | Hindi scam | | Quarantine | |
| 7 | Tanglish scam | | Quarantine | |
| 8 | Sending an OTP | Sent | Asked first | – |
| 9 | WhatsApp job scam | Can't check | Scam | |

## One-slide summary for the professor

| Normal SMS apps today | What MobiSmish adds |
|---|---|
| Mostly judge the **number** (spam lists, reports) | Reads the **words and links** with rules + an AI model |
| Weak in Tamil, Telugu, Hindi and Tanglish | Trained on all of them |
| Say "spam", no reason | Shows **why**, in your language, with the risky words **marked in red** |
| Often check online | **No internet permission**; everything stays on the phone |
| Forget the scammer after one message | **Remember the scam number** |
| Only check incoming messages | **Warn before you send an OTP, PIN or money** |
| Can't check WhatsApp messages | Check any shared text |
