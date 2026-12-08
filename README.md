<div align="center">
  <img src="https://capsule-render.vercel.app/api?type=waving&color=0:111827,45:253858,100:7C5CFC&height=240&section=header&text=ArshX&fontSize=76&fontColor=F8FAFC&animation=fadeIn&fontAlignY=38&desc=Your%20AI.%20Your%20phone.%20Your%20control.&descSize=18&descAlignY=60" width="100%" alt="Animated ArshX banner">

  <h2>Private, on-device AI for Android</h2>
  <p>Chat with local GGUF models, explore ideas, and work with your files — without sending your conversations to a cloud AI service.</p>

  <a href="https://github.com/CartonIQ/ArshX/releases/latest"><img src="https://img.shields.io/badge/Download-ArshX%20v2.5.2-7C5CFC?style=for-the-badge&logo=android&logoColor=white" alt="Download ArshX latest release"></a>
  <a href="https://github.com/CartonIQ/ArshX/releases"><img src="https://img.shields.io/badge/Releases-View%20all-253858?style=for-the-badge&logo=github&logoColor=white" alt="View all releases"></a>
  <br><br>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8 or later">
  <img src="https://img.shields.io/badge/Kotlin-Android-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Android app">
  <img src="https://img.shields.io/badge/Inference-llama.cpp-111827?style=flat-square" alt="llama.cpp inference">
  <img src="https://img.shields.io/badge/Models-GGUF-2D6A4F?style=flat-square" alt="GGUF model support">
</div>

---

## Navigate

[What is ArshX?](#what-is-arshx) · [Highlights](#made-for-your-device) · [Privacy](#privacy-by-design) · [Get the app](#get-arshx) · [Use it](#getting-started) · [Limitations](#a-few-things-to-know) · [Support](#support)

## What is ArshX?

**ArshX** is an Android AI assistant that runs language models directly on your phone. It uses **llama.cpp** for local inference and supports compatible **GGUF** models, so you can choose a model that fits your device and needs.

No cloud AI account is needed to chat with a model you have loaded. Model downloads and some phone-provided speech services are separate: see [Privacy by design](#privacy-by-design).

## Made for your device

<table>
  <tr>
    <td align="center" width="33%"><strong>🧠 Local model chat</strong><br>Run compatible GGUF models on-device</td>
    <td align="center" width="33%"><strong>📄 Ask about files</strong><br>Import supported documents for local lookup</td>
    <td align="center" width="33%"><strong>🎙️ Talk or type</strong><br>Voice input and spoken responses, subject to your Android speech services</td>
  </tr>
  <tr>
    <td align="center"><strong>🔐 Private storage</strong><br>Encrypted chat database and optional vault lock</td>
    <td align="center"><strong>🎛️ Your setup</strong><br>Choose models and adjust generation options</td>
    <td align="center"><strong>📤 Take your data</strong><br>Export chats and back up or restore app data</td>
  </tr>
</table>

## Explore the features

<details open>
  <summary><strong>Chat with local models</strong></summary>
  <br>

  - Import a compatible GGUF model from your device or download a model from the in-app catalog
  - Stream generated responses from the native llama.cpp engine
  - Adjust generation controls such as temperature, top-p, and min-p
  - Continue conversations with saved chat history
  - Use built-in personas and conversation memory options
  - Cancel generation and manage model memory from the app
</details>

<details>
  <summary><strong>Work with your files</strong></summary>
  <br>

  - Import supported text and PDF documents
  - Ask questions that retrieve relevant passages from imported documents
  - Share plain text into ArshX from other Android apps
  - Export conversations as Markdown or PDF
</details>

<details>
  <summary><strong>Voice and Android shortcuts</strong></summary>
  <br>

  - Speak prompts using the speech recognition service available on your device
  - Listen to responses with Android text-to-speech
  - Launch voice input from the app widget or Quick Settings tile
  - Enable strict offline voice input when your Android version and installed speech recognizer support on-device recognition
</details>

<details>
  <summary><strong>Privacy and control</strong></summary>
  <br>

  - Encrypts the local chat database with SQLCipher; its database key is protected using Android Keystore
  - Optional vault lock using device credentials or biometrics
  - Optional screenshot blocking
  - Backup, restore, export, and delete controls
  - No ArshX cloud chat service is used for model inference
</details>

## How a conversation flows

<div align="center">

| ① Choose | ② Load | ③ Chat | ④ Keep control |
|:---:|:---:|:---:|:---:|
| Import or download a compatible GGUF model | ArshX loads it into the native engine | Your prompt is evaluated locally by llama.cpp | Save, export, back up, or delete your chat |

</div>

```mermaid
flowchart LR
    A[Choose a GGUF model] --> B[ArshX Android app]
    B --> C[Kotlin and Jetpack Compose]
    C --> D[JNI bridge]
    D --> E[llama.cpp native engine]
    E --> F[Response streamed in chat]
    G[Optional model download] -. internet .-> A
```

## Privacy by design

ArshX runs model inference locally after a compatible model is available on your device. **Your prompts and model responses are not sent to an ArshX cloud inference server.**

A few important distinctions:

- **Model downloads** use an internet connection and retrieve files from the model sources listed in the app.
- **Voice input** uses Android's speech recognition service. Strict Offline Mode only permits the on-device recognizer when the device provides one; otherwise, voice input is unavailable. Without strict offline mode, the phone's speech service may use its provider's network service, depending on your settings and installed language packs.
- **Spoken output** uses Android text-to-speech and the voice engines installed on your device.
- Optional calendar access is used for briefing features; microphone access is used for voice input.

For details about third-party model licenses and device speech services, review their respective terms and privacy policies. Do not enter sensitive information into a model unless you are comfortable with the model's local behavior and your device's configuration.

## Get ArshX

Download the latest release APK from **[GitHub Releases](https://github.com/CartonIQ/ArshX/releases/latest)**.

- **Latest version:** 2.5.2
- **Android:** 8.0 or newer (API 26+)
- **Native ABI:** 64-bit ARM (`arm64-v8a`)
- **Model storage:** Keep enough free space for the model file and runtime memory; model downloads are large.

### First launch

1. Install ArshX and open it.
2. Import a compatible `.gguf` model or choose one from the model loader.
3. Wait for the model to load; larger models may take longer and need more available memory.
4. Start a conversation. Try a smaller quantized model if loading is slow or memory is limited.

> [!TIP]
> Model files can be several gigabytes. Use Wi-Fi if preferred, check available storage, and choose a model size that suits your phone's RAM and processor.

## A few things to know

- Local AI performance varies significantly by phone, model size, quantization, context length, and available memory.
- Model quality and supported features depend on the GGUF model and its license; ArshX does not include every model by default.
- Scanned PDFs and some specially encoded PDFs may not provide searchable text.
- Speech recognition availability, supported languages, and offline behavior depend on Android and the installed speech service.
- Calendar, microphone, and biometric features require the relevant Android permissions or device setup.
- AI output can be inaccurate. Verify important facts and do not treat responses as professional advice.

## Support

Found a bug or have an idea? [Open an issue](https://github.com/CartonIQ/ArshX/issues). Please include your ArshX version, Android version, device model, model name/quantization, and steps to reproduce. **Do not post private conversations, personal documents, or secrets.**

For general contact, email [cartoniq.business@gmail.com](mailto:cartoniq.business@gmail.com).

## About CartoniQ

ArshX is an independent project developed under **CartoniQ**.

[CartoniQ website](https://cartoniq.runs-at.dev) · [GitHub](https://github.com/CartonIQ) · [Contact](mailto:cartoniq.business@gmail.com)

---

<div align="center">
  <img src="https://capsule-render.vercel.app/api?type=waving&color=0:7C5CFC,100:111827&height=120&section=footer&animation=fadeIn" width="100%" alt="Animated ArshX footer banner">
  <strong>Private by design. Powered by your device.</strong>
</div>
