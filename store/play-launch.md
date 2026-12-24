# Google Play launch checklist — Atwar

Release files (made by `gradlew bundleRelease assembleRelease`, signed with `atwar-release.jks`):
- Play: `app/build/outputs/bundle/release/app-release.aab` (version 1.0.0, versionCode 2)
- Aptoide: `app/build/outputs/apk/release/app-release.apk` (same version)

Every new upload to either store needs `versionCode` raised by 1 in `app/build.gradle.kts`.

## 1. Before anything else (the owner)
- [ ] **Vaccine schedule**: check `vaccines_ly.json` against the National Centre for Disease Control. Doses marked
      `"verify": true` are guesses. Until then the vaccines screen keeps its draft notice.
- [ ] **أكل الطفل**: a paediatrician reads `child_foods.json` (especially the G6PD / fava beans note). Then set
      `"reviewed": true`.
- [ ] Back up `D:\code\mahd-keys\atwar-release.jks` and `keystore.properties` in two safe places (e.g. a USB stick
      and an encrypted cloud folder). Losing the key means the app can never be updated.
- [ ] Choose a support email.
- [ ] Host `store/privacy-policy.md` at a public URL (GitHub Pages or Google Sites), with the email filled in.
- [ ] Retake the 7 screenshots (the app has changed since 2026-10-13), using a made-up demo child only.

## 2. Play Console account
- [ ] Create a developer account at play.google.com/console ($25 once, identity check).
- [ ] Personal accounts must run a **closed test with at least 12 testers for 14 days in a row** before production.
      Recruit testers now (they need a Google account and must stay opted in for the 14 days).

## 3. Create the app
- Name: `أطوار: الحمل والطفل` · Default language: Arabic · App · Free.
- **App signing**: choose *use my own key* ("Export and upload a key from Java keystore") and upload
  `atwar-release.jks` through Play's PEPK tool. Then the Play and Aptoide copies have the same signature and can
  replace each other. Do NOT let Google generate a new key.

## 4. Forms in "App content" (suggested answers)
**Privacy policy**: the hosted URL.

**Ads**: no ads.

**App access**: all functionality is available without special access (no sign-in).

**Content rating** (IARC questionnaire): category *Reference, news or educational*. No violence, sexuality,
language, controlled substances, gambling, user interaction or sharing of location. Expected result: Everyone / 3+.

**Target audience**: 18 and over only (the app is for parents). Not designed for children → not in Families.

**Data safety**:
- Does the app collect or share user data? **No.** (Nothing leaves the phone: no INTERNET permission.)
- Is data encrypted in transit? Not applicable (no data sent).
- Can users request deletion? Data is on the device only; deleting the app or its data removes it.
- Note: Android Auto Backup copies the database to the user's own Google account. Google treats this as the
  platform's backup, not collection by the app, so it is not declared as "collected"; the privacy policy says so.

**Health apps declaration**: features → *pregnancy & parenting / medical reference & education*, plus
*reminders*. The app is not a medical device, gives no diagnosis or treatment, and says "does not replace a doctor".

**Government apps**: no. **Financial features**: none. **News app**: no.

## 5. Store listing
Copy the texts from `store/listing.md`: app name, short and full description, icon (512), feature graphic
(1024×500), screenshots. Category: Parenting. Contact: the support email.

## 6. Testing tracks
1. **Internal testing** (instant, up to 100 people): upload the AAB, install from Play's test link on your phone.
   Test the update prompt here: upload a second build with a higher versionCode, then open the app.
2. **Closed testing**: the 12+ testers for 14 days. Ask them to really use it and send feedback.
3. **Production**: apply for access after the 14 days (Play asks a few questions about the test), then release.
   Start with a staged rollout (e.g. 20 %).

## 7. Countries
Start with Libya, and add other Arab countries if wanted. The vaccine schedule is the Libyan one, which the listing says.
