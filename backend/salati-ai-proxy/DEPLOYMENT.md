# SALATI PRO — Secure AI Backend Proxy Deployment Guide

This backend proxy protects your LLM provider API key so **no secret credential is ever embedded inside the Android APK**.

## 1. Recommended Cloud Models (as of December 2026)
- **`gemini-3.5-flash-lite`** (Default): Strong Modern Standard & Yemeni Arabic comprehension, fast streaming, free tier available; paid rate ~$0.30 / 1M input tokens and ~$2.50 / 1M output tokens.
- **`gemini-3.8-flash`**: Higher-depth Arabic reasoning (~$0.75 / $3.75 per 1M tokens).
- **`gemini-3.1-flash-lite`**: Ultra-low-cost tier (~$0.25 / $1.50 per 1M tokens).
- Provider-agnostic: Set `AI_PROVIDER=openai_compatible` + `OPENAI_BASE_URL` + `OPENAI_API_KEY` to switch providers without modifying the Android app.

## 2. Deploy to Google Cloud Run (Recommended)
```bash
cd backend/salati-ai-proxy
gcloud run deploy salati-ai-proxy \
  --source . \
  --region me-central1 \
  --allow-unauthenticated \
  --set-env-vars="AI_PROVIDER=gemini,DEFAULT_MODEL=gemini-3.5-flash-lite,GEMINI_API_KEY=YOUR_KEY,APP_CLIENT_TOKEN=YOUR_APP_TOKEN,RATE_LIMIT_PER_MINUTE=20"
```

## 3. Connect SALATI PRO Android App
1. Open **مساعد صلاتي (SALATI AI)** inside the app.
2. Tap **إعدادات الذكاء (AI Settings)** in the top bar.
3. Paste your deployed HTTPS URL (e.g., `https://salati-ai-proxy-xxxxx.a.run.app`) and your `APP_CLIENT_TOKEN`.
4. Leave Routing Mode on **تلقائي (سحابي ثم محلي)** for automatic cloud-first streaming with local MediaPipe LiteRT `.task` offline fallback!
