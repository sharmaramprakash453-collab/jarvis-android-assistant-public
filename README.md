# Jarvis Android Assistant

A personal voice-assistant prototype with a browser app and a native Android app. The browser app is in `web/`; the Android Studio project is in the repository root.

Once GitHub Pages is enabled for this repository, the browser app will be available at https://sharmaramprakash453-collab.github.io/jarvis-android-assistant-public/ . On Android Chrome, open the link and use the menu’s **Install app** or **Add to Home screen** option.

## Use in Android Chrome (private/local)

The browser app needs a secure origin (`https://` or `localhost`) for microphone access. To run it privately on your Android phone:

1. While signed in to GitHub, download this private repository as a ZIP and extract it on your phone.
2. Install Termux from F-Droid, open it, and run:

   ```sh
   pkg update
   pkg install python
   termux-setup-storage
   cd ~/storage/downloads/jarvis-android-assistant-main/web
   python -m http.server 8080
   ```

3. Open Chrome on that same phone and visit `http://127.0.0.1:8080`. Use Chrome’s menu to **Add to Home screen** if you want an app-like shortcut.
4. Tap **AI and voice settings**, enter your OpenAI key, then use **Listen** or type a question. Optional voice cloning needs an ElevenLabs key and a recording upload confirmation.

The app does not save API keys; they remain in the current browser tab. Questions are sent to OpenAI. A voice sample is sent to ElevenLabs only after you confirm. Browser speech recognition may use the device/browser recognition service. Android Chrome does not allow websites to change system brightness or control other apps; use Quick Settings for brightness.

## What it can do

- Hindi voice input (`hi-IN`) with text entry as a fallback.
- In the browser, allowlisted brightness requests explain the Android limitation; the native app can change brightness after the user grants “Modify system settings” access.
- Online question answering through OpenAI's Chat Completions API.
- Browser speech synthesis by default, with optional ElevenLabs voice enrollment and speech. The native app uses Android text-to-speech by default.

This prototype does not execute arbitrary commands or control other apps.

## Build

Open this directory in Android Studio (Giraffe or newer) with Android SDK 35 installed, then sync and run the `app` configuration on an Android 8.0+ device. This repository does not yet include a Gradle wrapper.

The app asks for microphone permission at runtime. To change brightness, tap **Grant brightness access** and enable **Allow modifying system settings** in Android settings.

## Configure services (native Android app)

1. Create an OpenAI API key and enter it in the app. It is encrypted at rest using a key held by Android Keystore.
2. For voice cloning, enter an ElevenLabs API key. Record a voice sample and tap **Create my voice**. Review the upload warning and confirm; the sample is uploaded to ElevenLabs and the returned voice ID is stored on the device.
3. Keep provider keys private. This prototype calls providers directly from the phone; API keys in a mobile app can be extracted from a compromised device. Use a private backend proxy for stronger key protection.

Voice cloning availability, quotas, consent requirements, and supported formats depend on the provider and account plan.
