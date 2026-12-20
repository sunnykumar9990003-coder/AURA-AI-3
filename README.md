# FocusGuard AI — Android Starter Project (Kotlin)

Is project mein **Aura AI** video jaisi 3-layer blocking starter functionality hai:
1. **AccessibilityService (`BlockerAccessibilityService.kt`)**
   - `Netflix` (`com.netflix.mediaclient`) open hote hi turant Home Screen par bhej deta hai.
   - Chrome, Firefox, Opera, Brave, Edge, Samsung Internet, DuckDuckGo aur Google Search app mein adult keywords detect karke block karta hai.
   - Monk Mode active hone par Settings mein jakar uninstall/off karne se rokta hai.
2. **Device Admin (`FocusDeviceAdminReceiver.kt`)**
   - Direct Uninstall ko block karta hai.
3. **Hindi Voice Alert (`VoiceAlertManager.kt`)**
   - Android Text-to-Speech (Hindi) se block hone par warning bolta hai. (Aap isme `MediaPlayer` lagakar apni custom recorded MP3 voice bhi play kar sakte hain.)
4. **Local DNS VPN Starter (`LocalDnsVpnService.kt`)**
   - CleanBrowsing Adult Filter DNS (`185.228.168.168` / `185.228.169.168`) configure karta hai. Production mein full domain filtering ke liye isme packet-forwarding loop (ya Tun2Socks) add karna hoga.

## Android Studio mein Kaise Chalayein
1. Is ZIP ko unzip karein aur **Android Studio** mein `FocusGuard` folder open karein.
2. Gradle sync complete hone dein.
3. Phone ko USB debugging se connect karein ya Emulator par **Run** dabayein (`Build > Build APK` se `.apk` bhi bana sakte hain).
4. App open karke teeno permissions ON karein:
   - **1. Enable Accessibility Blocker**
   - **2. Enable Anti-Uninstall (Device Admin)**
   - **3. Start Browser DNS Shield (VPN)**
5. Phir **Activate 72-Hour Monk Mode Lock** par tap karein.
