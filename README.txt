PHONE SMOOTH - chalane ka tareeka
=================================
1. Computer par Android Studio install karein (free): developer.android.com/studio
2. Android Studio mein  File > Open  > is "PhoneSmooth" folder ko chunein.
3. Pehli baar "Gradle sync" apne aap chalega (internet chahiye) - 2-5 minute rukein.
4. Phone mein Settings > About phone > "Build number" par 7 baar tap karein (Developer mode on).
   Phir Developer options > USB debugging on karein.
5. Phone ko USB se jodein, Android Studio mein upar hare Run (play) button dabayein.

App mein kya hai:
- Storage aur RAM ka live status + saral "theek hai / saaf karein" sandesh
- Buttons jo seedha sahi Settings page kholte hain (cache saaf, apps hatao, background roko)
- Jo apps 30 din se use nahi hui unki list, tap karke uninstall
  (iske liye ek baar Usage access permission deni hoti hai)

Dhyan: Android doosri apps ko zabardasti band nahi karne deta, isliye app aapko
sahi jagah tak le jaati hai aur kaam aap ek tap mein khud karte hain.

BINA COMPUTER KE APK BANANA (GitHub se)
---------------------------------------
1. github.com par free account banayein > New repository (naam: PhoneSmooth).
2. "uploading an existing file" se is folder ki SAARI files upload karein
   (.github folder samet - hidden folder hai, isliye zip kholkar poora folder drag karein).
3. Upar "Actions" tab kholein > "Build APK" > "Run workflow".
4. 5-8 minute baad run khulkar neeche "Artifacts" mein PhoneSmooth-apk download karein.
5. Zip kholkar app-debug.apk phone mein install karein.
