PHONE SMOOTH v2.0
=================
Features:
- Phone Health Score (0-100) + saral salaah
- Storage, RAM aur Battery ka live status
- Badi files (50 MB+) dhundo aur hatao
- Duplicate files dhundo (sabse purani copy bachti hai)
- App-wise storage (kaun si app kitni jagah le rahi hai)
- Bekaar apps (30 din se nahi khuli) - tap karke uninstall
- WhatsApp junk (30 din se purani media)
- Battery ki jaankari aur tips
- Home screen widget (phone ki sehat ek nazar mein)
- Reminder (kam storage ka alert + hafte mein restart ki yaad)
- Hindi / English switch
- Dark mode (phone ki setting ke hisaab se)
- Safaayi ka history (ab tak kitni jagah khali ki)

APK BANANE KA TAREEKA (GitHub se)
---------------------------------
1. Apni repository mein purani files ki jagah is folder ki SAARI files upload karein
   (app folder, build.gradle, settings.gradle, gradle.properties, README.txt).
   Naam same hone par GitHub purani file replace kar deta hai.
   .github/workflows/build-apk.yml pehle se aapki repository mein hai, use mat chhedein.
2. Actions tab > "Build APK" ka naya run apne aap shuru hoga (ya Run workflow dabayein).
3. Hara tick aane par Artifacts se PhoneSmooth-apk download karein.
4. Zip kholkar app-debug.apk install karein (purani app ke upar update ho jayegi).

PERMISSIONS (sab aap khud dete hain, kuch bhi apne aap nahi hota):
- All files access: badi/duplicate/WhatsApp files dhundne aur hatane ke liye
- Usage access: bekaar apps aur app-storage dekhne ke liye
- Notifications: sirf reminder on karne par
App internet use nahi karti. Koi data phone se bahar nahi jata.
