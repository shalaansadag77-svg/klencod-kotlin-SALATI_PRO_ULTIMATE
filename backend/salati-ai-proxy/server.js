'use strict';
const express = require('express');

const app = express();
app.use(express.json({ limit: '128kb' }));

const PORT = Number(process.env.PORT || 8080);
const AI_PROVIDER = (process.env.AI_PROVIDER || 'gemini').toLowerCase();
const GEMINI_API_KEY = process.env.GEMINI_API_KEY || '';
const OPENAI_API_KEY = process.env.OPENAI_API_KEY || '';
const OPENAI_BASE_URL = (process.env.OPENAI_BASE_URL || 'https://api.openai.com/v1').replace(/\/$/, '');
const DEFAULT_MODEL = process.env.DEFAULT_MODEL || 'gemini-3.5-flash-lite';
const APP_CLIENT_TOKEN = process.env.APP_CLIENT_TOKEN || '';
const RATE_LIMIT_PER_MINUTE = Number(process.env.RATE_LIMIT_PER_MINUTE || 20);
const MAX_MESSAGES = Number(process.env.MAX_MESSAGES || 16);
const MAX_CHAR_PER_MESSAGE = Number(process.env.MAX_CHAR_PER_MESSAGE || 4000);

// Sliding-window in-memory rate limiter per IP
const rateBuckets = new Map();
function checkRateLimit(ip) {
  const now = Date.now();
  const windowMs = 60_000;
  const list = (rateBuckets.get(ip) || []).filter((ts) => now - ts < windowMs);
  if (list.length >= RATE_LIMIT_PER_MINUTE) return false;
  list.push(now);
  rateBuckets.set(ip, list);
  return true;
}

app.get('/health', (_req, res) => {
  res.json({ status: 'ok', provider: AI_PROVIDER, defaultModel: DEFAULT_MODEL });
});

app.post('/v1/chat/stream', async (req, res) => {
  const clientIp = req.headers['x-forwarded-for']?.toString().split(',')[0]?.trim() || req.ip || 'unknown';
  if (!checkRateLimit(clientIp)) {
    return res.status(429).json({ error: 'Rate limit exceeded. Please wait a minute.' });
  }

  if (APP_CLIENT_TOKEN) {
    const auth = req.headers.authorization || '';
    if (auth !== `Bearer ${APP_CLIENT_TOKEN}`) {
      return res.status(401).json({ error: 'Unauthorized client token.' });
    }
  }

  const { model, systemPrompt, messages } = req.body || {};
  if (!Array.isArray(messages) || messages.length === 0 || messages.length > MAX_MESSAGES) {
    return res.status(400).json({ error: 'Invalid messages array.' });
  }
  for (const m of messages) {
    if (!m || typeof m.content !== 'string' || m.content.length > MAX_CHAR_PER_MESSAGE) {
      return res.status(400).json({ error: 'Message content invalid or too long.' });
    }
  }

  const chosenModel = (typeof model === 'string' && model.trim()) ? model.trim() : DEFAULT_MODEL;
  res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
  res.setHeader('Cache-Control', 'no-cache');
  res.setHeader('Connection', 'keep-alive');

  const controller = new AbortController();
  req.on('close', () => controller.abort());

  try {
    if (AI_PROVIDER === 'gemini') {
      if (!GEMINI_API_KEY) throw new Error('GEMINI_API_KEY is not configured on server.');
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(chosenModel)}:streamGenerateContent?alt=sse&key=${encodeURIComponent(GEMINI_API_KEY)}`;
      const body = {
        systemInstruction: systemPrompt ? { parts: [{ text: String(systemPrompt).slice(0, 6000) }] } : undefined,
        contents: messages.map((m) => ({
          role: m.role === 'assistant' ? 'model' : 'user',
          parts: [{ text: m.content }]
        }))
      };
      const upstream = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
        signal: controller.signal
      });
      if (!upstream.ok || !upstream.body) {
        const errTxt = await upstream.text();
        res.write(`data: ${JSON.stringify({ error: `Upstream Gemini HTTP ${upstream.status}: ${errTxt.slice(0, 140)}`, done: true })}\n\n`);
        return res.end();
      }
      const reader = upstream.body.getReader();
      const decoder = new TextDecoder();
      let buf = '';
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buf += decoder.decode(value, { stream: true });
        const lines = buf.split('\n');
        buf = lines.pop() || '';
        for (const raw of lines) {
          const line = raw.trim();
          if (!line.startsWith('data:')) continue;
          const jsonStr = line.slice(5).trim();
          if (!jsonStr || jsonStr === '[DONE]') continue;
          try {
            const parsed = JSON.parse(jsonStr);
            const delta = parsed?.candidates?.[0]?.content?.parts?.map((p) => p.text || '').join('') || '';
            if (delta) res.write(`data: ${JSON.stringify({ delta, done: false })}\n\n`);
          } catch (_) { /* skip partial chunk */ }
        }
      }
      res.write(`data: ${JSON.stringify({ delta: '', done: true })}\n\n`);
      return res.end();
    } else {
      if (!OPENAI_API_KEY) throw new Error('OPENAI_API_KEY is not configured on server.');
      const upstream = await fetch(`${OPENAI_BASE_URL}/chat/completions`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${OPENAI_API_KEY}`
        },
        body: JSON.stringify({
          model: chosenModel,
          stream: true,
          messages: [
            ...(systemPrompt ? [{ role: 'system', content: String(systemPrompt).slice(0, 6000) }] : []),
            ...messages.map((m) => ({ role: m.role === 'assistant' ? 'assistant' : 'user', content: m.content }))
          ]
        }),
        signal: controller.signal
      });
      if (!upstream.ok || !upstream.body) {
        res.write(`data: ${JSON.stringify({ error: `Upstream HTTP ${upstream.status}`, done: true })}\n\n`);
        return res.end();
      }
      const reader = upstream.body.getReader();
      const decoder = new TextDecoder();
      let buf = '';
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buf += decoder.decode(value, { stream: true });
        const lines = buf.split('\n');
        buf = lines.pop() || '';
        for (const raw of lines) {
          const line = raw.trim();
          if (!line.startsWith('data:')) continue;
          const jsonStr = line.slice(5).trim();
          if (jsonStr === '[DONE]') break;
          try {
            const parsed = JSON.parse(jsonStr);
            const delta = parsed?.choices?.[0]?.delta?.content || '';
            if (delta) res.write(`data: ${JSON.stringify({ delta, done: false })}\n\n`);
          } catch (_) { /* ignore */ }
        }
      }
      res.write(`data: ${JSON.stringify({ delta: '', done: true })}\n\n`);
      return res.end();
    }
  } catch (err) {
    if (err.name !== 'AbortError') {
      res.write(`data: ${JSON.stringify({ error: err.message || 'Proxy error', done: true })}\n\n`);
    }
    return res.end();
  }
});

app.listen(PORT, () => {
  console.log(`SALATI AI Proxy running on port ${PORT} (provider=${AI_PROVIDER}, model=${DEFAULT_MODEL})`);
});
