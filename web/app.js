const questionInput = document.querySelector("#question");
const openAiKeyInput = document.querySelector("#openAiKey");
const elevenLabsKeyInput = document.querySelector("#elevenLabsKey");
const statusText = document.querySelector("#status");
const answerBox = document.querySelector("#answer");
const createVoiceButton = document.querySelector("#createVoice");
const forgetVoiceButton = document.querySelector("#forgetVoice");
const voiceInfo = document.querySelector("#voiceInfo");
const recordVoiceButton = document.querySelector("#recordVoice");

let recognition;
let recorder;
let voiceSample;
let mediaStream;
let audioPlayer;

const savedVoiceId = localStorage.getItem("jarvis-elevenlabs-voice-id");
if (savedVoiceId) {
  forgetVoiceButton.hidden = false;
  voiceInfo.textContent = "A voice ID is saved in this browser. Add your ElevenLabs key to use it.";
}

function setStatus(message) {
  statusText.textContent = message;
}

function setAnswer(text) {
  answerBox.textContent = text;
  answerBox.hidden = false;
}

function brightnessIntent(text) {
  const normalized = text.toLocaleLowerCase();
  const mentionsBrightness = ["brightness", "bright", "roshni", "screen light"]
    .some((word) => normalized.includes(word));
  const asksLower = ["kam", "low", "down", "decrease", "dim"]
    .some((word) => normalized.includes(word));
  const asksHigher = ["badha", "zyada", "up", "increase", "high"]
    .some((word) => normalized.includes(word));
  return mentionsBrightness && (asksLower || asksHigher);
}

async function askJarvis() {
  const text = questionInput.value.trim();
  if (!text) {
    setStatus("Speak or type a question first.");
    return;
  }
  if (brightnessIntent(text)) {
    setStatus("Android Chrome cannot change phone brightness. Swipe down to open Quick Settings and adjust Brightness.");
    setAnswer("I can’t change system brightness from a browser. Use your phone’s Quick Settings.");
    speakText("Browser se phone ki brightness change nahi kar sakta. Quick Settings se brightness badlein.");
    return;
  }

  const apiKey = openAiKeyInput.value.trim();
  if (!apiKey) {
    setStatus("Enter your OpenAI API key in AI and voice settings first.");
    return;
  }

  setStatus("Getting an answer...");
  answerBox.hidden = true;
  try {
    const response = await fetch("https://api.openai.com/v1/chat/completions", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${apiKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        model: "gpt-4o-mini",
        messages: [{
          role: "user",
          content: `Answer briefly in the language used by the user: ${text}`,
        }],
      }),
    });
    const data = await response.json();
    if (!response.ok) {
      throw new Error(data.error?.message || `OpenAI request failed (${response.status})`);
    }
    const answer = data.choices?.[0]?.message?.content?.trim();
    if (!answer) throw new Error("OpenAI returned an empty answer.");
    setAnswer(answer);
    setStatus("Ready");
    speakText(answer);
  } catch (error) {
    setStatus(`Could not get an answer: ${error.message}`);
  }
}

async function speakText(text) {
  const apiKey = elevenLabsKeyInput.value.trim();
  const voiceId = localStorage.getItem("jarvis-elevenlabs-voice-id");
  if (apiKey && voiceId) {
    try {
      const response = await fetch(
        `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(voiceId)}`,
        {
          method: "POST",
          headers: {
            "xi-api-key": apiKey,
            "Content-Type": "application/json",
            "Accept": "audio/mpeg",
          },
          body: JSON.stringify({ text, model_id: "eleven_multilingual_v2" }),
        },
      );
      if (!response.ok) {
        const detail = await response.text();
        throw new Error(detail || `ElevenLabs request failed (${response.status})`);
      }
      const audioUrl = URL.createObjectURL(await response.blob());
      if (audioPlayer) {
        audioPlayer.pause();
        URL.revokeObjectURL(audioPlayer.src);
      }
      audioPlayer = new Audio(audioUrl);
      audioPlayer.addEventListener("ended", () => URL.revokeObjectURL(audioUrl), { once: true });
      await audioPlayer.play();
      return;
    } catch (error) {
      setStatus(`Cloned voice unavailable; using browser voice. ${error.message}`);
    }
  }

  if (!("speechSynthesis" in window)) {
    setStatus("This browser does not support spoken replies.");
    return;
  }
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = "hi-IN";
  window.speechSynthesis.speak(utterance);
}

function listen() {
  const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!Recognition) {
    setStatus("Speech recognition is not available in this browser. Type your question instead.");
    return;
  }
  recognition?.abort();
  recognition = new Recognition();
  recognition.lang = "hi-IN";
  recognition.interimResults = false;
  recognition.maxAlternatives = 1;
  recognition.onstart = () => setStatus("Listening...");
  recognition.onerror = (event) => setStatus(`Speech recognition failed: ${event.error}`);
  recognition.onresult = (event) => {
    const spoken = event.results?.[0]?.[0]?.transcript;
    if (!spoken) {
      setStatus("I didn't catch that. Try again.");
      return;
    }
    questionInput.value = spoken;
    askJarvis();
  };
  try {
    recognition.start();
  } catch (error) {
    setStatus(`Could not start listening: ${error.message}`);
  }
}

async function recordVoiceSample() {
  if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) {
    setStatus("Voice recording is not supported here. Open this page over HTTPS in Chrome.");
    return;
  }
  try {
    mediaStream = await navigator.mediaDevices.getUserMedia({ audio: true });
    const mimeType = ["audio/webm;codecs=opus", "audio/webm", "audio/mp4"]
      .find((type) => MediaRecorder.isTypeSupported(type));
    recorder = mimeType ? new MediaRecorder(mediaStream, { mimeType }) : new MediaRecorder(mediaStream);
    const chunks = [];
    recorder.ondataavailable = (event) => {
      if (event.data.size) chunks.push(event.data);
    };
    recorder.onstop = () => {
      voiceSample = new Blob(chunks, { type: recorder.mimeType || "audio/webm" });
      mediaStream?.getTracks().forEach((track) => track.stop());
      mediaStream = null;
      createVoiceButton.disabled = voiceSample.size === 0;
      setStatus(voiceSample.size ? "Sample recorded. It stays in this tab until you confirm upload." : "No audio was recorded.");
    };
    recorder.start();
    createVoiceButton.disabled = true;
    recordVoiceButton.textContent = "Stop recording";
    setStatus("Recording. Tap Stop recording when finished.");
  } catch (error) {
    mediaStream?.getTracks().forEach((track) => track.stop());
    mediaStream = null;
    setStatus(`Could not access microphone: ${error.message}`);
  }
}

function stopVoiceRecording() {
  if (recorder?.state === "recording") recorder.stop();
  recordVoiceButton.textContent = "Record voice sample";
}

async function createVoice() {
  const apiKey = elevenLabsKeyInput.value.trim();
  if (!apiKey) {
    setStatus("Enter your ElevenLabs API key first.");
    return;
  }
  if (!voiceSample?.size) {
    setStatus("Record a voice sample first.");
    return;
  }
  if (!window.confirm("This will upload your recording to ElevenLabs to create a voice. Continue only if this is your voice and you agree to their processing terms.")) {
    return;
  }
  const form = new FormData();
  const extension = voiceSample.type.includes("mp4") ? "m4a" : "webm";
  form.append("name", "Personal Jarvis Voice");
  form.append("files", voiceSample, `voice-sample.${extension}`);
  setStatus("Creating your voice...");
  createVoiceButton.disabled = true;
  try {
    const response = await fetch("https://api.elevenlabs.io/v1/voices/add", {
      method: "POST",
      headers: { "xi-api-key": apiKey },
      body: form,
    });
    const data = await response.json();
    if (!response.ok) {
      throw new Error(data.detail?.message || data.detail || `ElevenLabs request failed (${response.status})`);
    }
    if (!data.voice_id) throw new Error("ElevenLabs did not return a voice ID.");
    localStorage.setItem("jarvis-elevenlabs-voice-id", data.voice_id);
    forgetVoiceButton.hidden = false;
    voiceInfo.textContent = "Voice ID saved in this browser. Add your ElevenLabs key each session to speak with it.";
    voiceSample = null;
    setStatus("Your voice was created.");
  } catch (error) {
    setStatus(`Could not create voice: ${error.message}`);
    createVoiceButton.disabled = false;
  }
}

document.querySelector("#send").addEventListener("click", askJarvis);
document.querySelector("#listen").addEventListener("click", listen);
recordVoiceButton.addEventListener("click", () => {
  if (recorder?.state === "recording") stopVoiceRecording();
  else recordVoiceSample();
});
createVoiceButton.addEventListener("click", createVoice);
forgetVoiceButton.addEventListener("click", () => {
  localStorage.removeItem("jarvis-elevenlabs-voice-id");
  forgetVoiceButton.hidden = true;
  voiceInfo.textContent = "Saved voice ID removed from this browser.";
});
document.querySelector("#stopSpeaking").addEventListener("click", () => {
  window.speechSynthesis?.cancel();
  if (audioPlayer) {
    audioPlayer.pause();
    audioPlayer.currentTime = 0;
  }
});
questionInput.addEventListener("keydown", (event) => {
  if (event.key === "Enter" && !event.shiftKey) {
    event.preventDefault();
    askJarvis();
  }
});

const secureOrigin = location.protocol === "https:"
  || location.hostname === "localhost"
  || location.hostname === "127.0.0.1";
if ("serviceWorker" in navigator && secureOrigin) {
  window.addEventListener("load", () => navigator.serviceWorker.register("./service-worker.js"));
}
