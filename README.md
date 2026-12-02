# VoiceMod Android App

## GitHub থেকে APK বানানোর নিয়ম (How to Build APK on GitHub)

এই প্রজেক্টে **GitHub Actions** অটোমেটিক APK বিল্ড সিস্টেম সেটআপ করা আছে।

### ধাপসমূহ:
1. প্রজেক্টটি আপনার **GitHub Repository**-তে পুশ (Push) করুন।
2. GitHub-এ আপনার রিপোজিটরির **Actions** ট্যাবে যান।
   - প্রথমবার নতুন রিপোজিটরি হলে যদি **"I understand my workflows, go ahead and enable them"** বাটন দেখায়, সেটিতে ক্লিক করুন।
3. বাম পাশ থেকে **Build Android APK** সিলেক্ট করুন।
   - কোড পুশ করলেই এটি অটোমেটিক চালু হবে (৩-৪ মিনিট পর সবুজ `✓` চিহ্ন আসবে), অথবা **Run workflow** বাটনে ক্লিক করেও চালাতে পারবেন।
4. বিল্ড শেষ হলে (`✓` সবুজ চিহ্ন দেখালে) নিচের **Artifacts** সেকশন থেকে **`VoiceMod-APK`** ডাউনলোড করুন।
5. ডাউনলোড করা ZIP ফাইলটি Extract করে ভেতরের `VoiceMod-debug.apk` ফাইলটি ফোনে ইনস্টল করুন।

---

### ঐচ্ছিক: Release APK সাইন করার জন্য
যদি নিজস্ব Keystore দিয়ে Release APK বানাতে চান, তাহলে GitHub Repository-র **Settings → Secrets and variables → Actions** এ নিচের তিনটি Secret যোগ করুন:
- `KEYSTORE_BASE64` (আপনার `.jks` ফাইলের Base64 টেক্সট, key alias: `upload`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`
