# Anchal AI — Termux starter project

Android Kotlin + Jetpack Compose app with Gemini API chat, speech-to-text launch, text-to-speech, YouTube/browser shortcuts and a settings UI.

## What's included
- Compose chat UI and animated orb greeting
- Gemini REST API chat (key is manually entered)
- Voice input via Android speech recognition activity
- Text-to-speech
- YouTube and web shortcuts
- Android app chooser
- Settings for model, assistant name, language and speak replies

## Not yet included
This starter is not the entire ambitious spec: persistent secure key storage, Room chat history, notes/reminders, streaming, dedicated coding tools, notification scheduling, and full app-name intent resolution are not implemented. The settings API test button is not yet wired to a network check. Do not treat this as release-ready.

## Termux setup
Install JDK and Gradle where available:
```bash
pkg update
pkg install openjdk-17 gradle
```
Set environment (path may differ):
```bash
export JAVA_HOME=$PREFIX/lib/jvm/java-17
export PATH=$JAVA_HOME/bin:$PATH
```
You need Android SDK platform 35 and build-tools 35 installed and configured:
```bash
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
```
If Termux doesn't have compatible Android SDK packages, obtaining/configuring SDK tools may require a separate setup guide. This zip does not include the Gradle wrapper binary/JAR; run Gradle installed from Termux:
```bash
gradle assembleDebug
```
APK output:
`app/build/outputs/apk/debug/app-debug.apk`

Install APK using:
```bash
termux-open app/build/outputs/apk/debug/app-debug.apk
```

## Gemini API
Get an API key from Google AI Studio and enter it inside app Settings. Check Google's current model availability. The app sends the key directly to Google's API over HTTPS. Do not share your key or commit it to source control.
