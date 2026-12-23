# MobiSmish

An Android SMS app that warns about scam messages ("smishing"). Everything happens on the phone: the
app has no internet permission.

It understands English, Hindi, Tamil and Telugu, and Indian languages typed in English letters. Its own
screens are available in English, Hindi, Tamil and Telugu.

## What it does

- Sends and receives SMS as the phone's default SMS app
- Puts every new message into one of three groups:

  | Result | What happens |
  |---|---|
  | Safe | Normal inbox |
  | Suspicious | Inbox, with a warning |
  | Scam | Quarantine, with a silent notification |

- Explains every flagged message ("Why was this flagged?")
- Lets you restore quarantined messages; deletes them after 30 days (or 6)
- Checks text shared, selected or pasted from WhatsApp and other apps
- Has a button for the cybercrime helpline, 1930

### New in version 1.2

- **Links you can tap.** Tapping a link first shows where it really goes and whether it looks safe, then
  lets you copy it or open it in your browser. Links in scams show a red warning and "Open anyway".
  Long-pressing a message also lists its links.
- **Fewer false alarms on operator messages.** Messages from Jio, Airtel and BSNL's own sender IDs
  (such as `JT-JIOINF-S`) are no longer flagged by the AI when the rules find nothing wrong; their own
  sites (JioCinema, JioMart, JioSaavn, Airtel Xstream and others) are known official sites. Fake "Jio"
  messages from ordinary numbers are still caught.
- Release APKs are signed with the project's own key.

### New in version 1.1

What normal SMS apps don't do:

- **Scam number memory.** Once a number sends a scam, its later messages also go to quarantine, even
  harmless-looking ones, and its chat shows a red warning. Restoring a message forgets the number.
  Contacts are never affected.
- **OTP and money guard.** Before you send an OTP, PIN, password, card number or a money message to a
  number that is not in your contacts, the app asks first. Any message to a known scam number also asks
  first. A risky quick reply from a notification is held back, and tapping the notification opens the
  chat with the reply ready to check.
- **Danger words marked.** The words and links that made a message look like a scam are marked in red,
  inside the message itself.
- **Speed shown.** "Why was this flagged?" says how long the check took on the phone, without internet.
  The first message after a minute of quiet includes loading the AI model (about 2–3 seconds).

- **Translate.** A message, a quarantined scam or checked text can be opened in the Google Translate app,
  after a pop-up that says Google Translate may use the internet. MobiSmish itself still has no internet
  permission; if Google Translate is missing, its Play Store page opens.

A side-by-side demo against a normal SMS app is described in [docs/DEMO_SCRIPT.md](docs/DEMO_SCRIPT.md).

## How a message is checked

1. **Rules** (`detect/RuleEngine.kt`) look at the sender, the links and the wording. A link is judged only
   by its address: copied or misspelled company names, hidden or shortened addresses, risky endings and
   APK files. The app never opens a link.
2. **AI model** (`detect/ScamModel.kt`): indic-e5-small, fine-tuned for this project, compressed to 69 MB
   and run with ONNX Runtime.
3. **Both together** (`detect/ScamDetector.kt`):

   | Rules | AI model | Result |
   |---|---|---|
   | Scam | Scam or unsure | Scam |
   | Scam | Genuine | Suspicious |
   | Suspicious | Scam | Scam |
   | Suspicious | Not sure it is a scam | Suspicious |
   | Safe | Scam | Suspicious |

   Contacts are never quarantined. If the model fails or is too slow, the rules decide alone.

## Results

Test messages were not used for training or for choosing settings. Full tables: `ml/results`.

**The app's layers** (`system_results.csv`), measured with the app's own code:

| Test set | System | Scams warned about or hidden | Genuine messages flagged | Genuine messages hidden |
|---|---|---|---|---|
| Indian languages, AI-written (198 scams, 203 genuine) | Rules | 45.5% | 4.9% | 0 |
| | AI model | 84.8% | 3.4% | 1 |
| | **Both** | **91.9%** | 8.4% | 1 |
| English, real (948 scams, 610 genuine) | Rules | 14.5% | 1.0% | 0 |
| | AI model | 81.5% | 2.3% | 4 |
| | **Both** | **81.9%** | 3.3% | 4 |

Using both layers finds more scams, at the cost of more warnings on genuine ones. Since the fine-tuning
on 2026-12-19, a message from a personal number that the AI is very sure about is hidden even when the
rules found nothing. Quarantine now hides 62.6% of the Indian-language scams (was 38.4%) and 54.0% of the
English ones (was 14.2%). The cost: 5 of 813 genuine messages were hidden (was 0). All 5 were company
messages (a card offer, a job site, a bill); on a phone these come from registered sender IDs such as
"AX-SBICRD", which this rule never hides, but the data sets have no senders, so they count here. The
settings were chosen on the validation set only; the old results are in `system_results_v1.0.csv`.

The rules also stopped flagging bank safety tips ("we will never ask for your OTP"), OTPs for the delivery
person, "you won't", cards blocked at your own request, and KYC reminders that point to the branch or
the official app without a link.

**indic-e5-small against TF-IDF + logistic regression** (`results.csv`, `comparison.png`): e5 scored higher
on all Indian-language sets, but on real English the two are about equal (F1 0.943 and 0.939, p = 0.55).

### Limits of these results

- All Indian-language test messages were written by AI, and some sets have fewer than 30 messages.
- The data sets hide links and have no senders, so the rules are tested at a disadvantage. "AI-written"
  and "hidden links" both mean that results on real messages will differ.
- The Hindi, Tamil and Telugu examples and the translated screens still need a check by fluent speakers.
- Links are judged by address only. A scam site with an ordinary name looks like any unknown link.

## Build and test

Needs JDK 17 or later and the Android SDK (path in `local.properties`).

The AI model file (66 MB) is too big for git. Download `mobismish.onnx` from the
[latest release](https://github.com/GOWSHIKRAJ/MobiSmish/releases/latest) and put it in
`app/src/main/assets/model/`, or make it yourself (see "Training again").

```powershell
.\gradlew.bat assembleRelease                # APKs in app\build\outputs\apk\release
.\gradlew.bat testDebugUnitTest lintDebug    # all tests, without a phone
.\gradlew.bat testDebugUnitTest --tests "*SystemEvaluation" "-Pevaluate=true"   # results table
```

`AppTest` runs the whole app with the real model on a simulated Android 12 phone and saves pictures of the
screens in `docs/screenshots`. `ScamModelTest` compares a real phone with Colab. Install it with `adb install`
and start it with `adb shell am instrument`; `connectedAndroidTest` would uninstall the app and delete its data.

The release APK is signed with this computer's debug key, so it can update the test version. Publishing in
the Play Store needs a separate key.

### Demo without a real SMS (debug build only)

```powershell
adb shell am broadcast -f 32 -n com.mobismish.app/.DemoMessageReceiver --es sample scam_ta
```

Samples: `scam_en`, `scam_hi`, `scam_ta`, `scam_te`, `scam_romanized`, `scam_job`, `suspicious`, `safe_otp`,
`safe_ta`. Use `check` to log every verdict and `clear` to remove the demo messages and forget the demo numbers.

### Training again

1. `ml/scripts/download_data.py`, then `ml/scripts/build_dataset.py`
2. Run `ml/train_mobismish.ipynb` in Google Colab with a GPU
3. Put the files from `mobismish_model.zip` in `ml/output/model` and the result files in `ml/results`
4. `ml/scripts/export_to_app.py`

`mobismish.onnx` is not in git because of its size; step 4 copies it into the app.

## Credits

- AI model based on [cidcodes/indic-e5-small](https://huggingface.co/cidcodes/indic-e5-small) (MIT)
- Data: [Scam Shield SMS](https://huggingface.co/datasets/rasheq/scam-shield-sms) and
  [Indian Scam SMS](https://huggingface.co/datasets/Ridham115/indian-scam-sms-synthetic-audited), both
  CC BY 4.0, cleaned and combined, plus examples written for this project
- [ONNX Runtime](https://onnxruntime.ai) (MIT), Android Jetpack and Kotlin (Apache 2.0)

## Licence

MobiSmish is free software under the [GNU General Public License v3.0](LICENSE): you may use, study,
share and change it, and shared changes must stay under the same licence. The data sets (CC BY 4.0) and
the base model (MIT) keep their own licences, listed under Credits.
