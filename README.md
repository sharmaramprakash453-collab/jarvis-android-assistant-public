# Jarvis Android Assistant

A personal Android voice assistant prototype. It can recognize Hindi/English speech, lower or raise screen brightness, ask questions through the OpenAI API, and speak answers. An optional ElevenLabs voice-cloning flow records a voice sample and uploads it only after an explicit confirmation.

## What it can do

- Hindi voice input (`hi-IN`) with text entry as a fallback.
- Local allowlisted screen-brightness commands. Android requires the user to grant the app “Modify system settings” access.
- Online question answering through OpenAI's Chat Completions API.
- Android text-to-speech by default, with optional ElevenLabs voice enrollment and speech.

This prototype does not execute arbitrary commands or control other apps. Speech recognition may use the Android device's configured recognition service. Questions are sent to OpenAI; a voice sample is sent to ElevenLabs only when the user confirms enrollment.

## Build

Open this directory in Android Studio (Giraffe or newer) with Android SDK 35 installed, then sync and run the `app` configuration on an Android 8.0+ device. This repository does not yet include a Gradle wrapper.

The app asks for microphone permission at runtime. To change brightness, tap **Grant brightness access** and enable **Allow modifying system settings** in Android settings.

## Configure services

1. Create an OpenAI API key and enter it in the app. It is encrypted at rest using a key held by Android Keystore.
2. For voice cloning, enter an ElevenLabs API key. Record a voice sample and tap **Create my voice**. Review the upload warning and confirm; the sample is uploaded to ElevenLabs and the returned voice ID is stored on the device.
3. Keep provider keys private. This prototype calls providers directly from the phone; API keys in a mobile app can be extracted from a compromised device. Use a private backend proxy for stronger key protection.

Voice cloning availability, quotas, consent requirements, and supported formats depend on the provider and account plan.
