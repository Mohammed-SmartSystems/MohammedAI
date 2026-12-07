require('dotenv').config();
const express = require('express');
const cors = require('cors');

const app = express();
app.use(cors());
app.use(express.json({ limit: '12mb' }));

const GEMINI_API_KEY = process.env.GEMINI_API_KEY || '';
const GEMINI_MODEL = process.env.GEMINI_MODEL || 'gemini-2.5-flash';
const SERPER_API_KEY = process.env.SERPER_API_KEY || '';

app.get('/health', (req, res) => {
  res.json({
    status: 'ok',
    visionConfigured: Boolean(GEMINI_API_KEY),
    searchConfigured: Boolean(SERPER_API_KEY)
  });
});

// Vision AI Analysis Endpoint
app.post('/api/v1/vision/analyze', async (req, res) => {
  try {
    const { imageBase64, ocrText, userPrompt, language = 'ar', mode = 'auto' } = req.body;
    if (!imageBase64) {
      return res.status(400).json({ error: 'imageBase64 is required' });
    }
    if (!GEMINI_API_KEY) {
      return res.status(503).json({
        error: 'GEMINI_API_KEY is not configured on backend',
        code: 'MISSING_API_KEY'
      });
    }

    const systemInstruction = language === 'ar'
      ? `أنت محرك التحليل البصري لتطبيق العدسة الذكية MOHAMMED AI (لست شات بوت). حلل الصورة الملتقطة بدقة وأعد JSON فقط بالحقول التالية:
{
  "title": "عنوان مختصر للمحتوى",
  "summary": "ملخص واضح ومباشر لما يظهر في الصورة",
  "category": "document | product | educational | video_frame | scene | code | ui",
  "objects": ["قائمة الأشياء أو الأجهزة الظاهرة"],
  "explanation": "شرح علمي أو تعليمي أو تقني مفيد للمحتوى",
  "translation": "ترجمة النص الظاهر إلى العربية أو الإنجليزية إذا وجد نص",
  "searchQueries": ["استعلام بحث دقيق 1", "استعلام بحث دقيق 2"]
}`
      : `You are the visual analysis engine for MOHAMMED AI Smart Lens. Analyze the image and return ONLY valid JSON with fields: title, summary, category, objects, explanation, translation, searchQueries.`;

    const promptText = userPrompt
      ? `${systemInstruction}\n\nOCR Context:\n${ocrText || 'None'}\n\nSpecific Lens Request: ${userPrompt}`
      : `${systemInstruction}\n\nMode: ${mode}\nOCR Context:\n${ocrText || 'None'}`;

    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent?key=${GEMINI_API_KEY}`;
    const response = await fetch(endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        contents: [{
          parts: [
            { text: promptText },
            { inline_data: { mime_type: 'image/jpeg', data: imageBase64 } }
          ]
        }],
        generationConfig: {
          responseMimeType: 'application/json',
          temperature: 0.2
        }
      })
    });

    const data = await response.json();
    if (!response.ok) {
      return res.status(response.status).json({ error: data.error?.message || 'Gemini API error' });
    }

    const rawText = data?.candidates?.[0]?.content?.parts?.[0]?.text || '{}';
    const parsed = JSON.parse(rawText);
    res.json({ provider: 'gemini', model: GEMINI_MODEL, result: parsed });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// Web Search & References Endpoint
app.post('/api/v1/search', async (req, res) => {
  try {
    const { query, language = 'ar' } = req.body;
    if (!query || !query.trim()) {
      return res.status(400).json({ error: 'query is required' });
    }

    if (SERPER_API_KEY) {
      const serperRes = await fetch('https://google.serper.dev/search', {
        method: 'POST',
        headers: {
          'X-API-KEY': SERPER_API_KEY,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({ q: query, hl: language, num: 6 })
      });
      const serperData = await serperRes.json();
      const results = (serperData.organic || []).map(item => ({
        title: item.title,
        url: item.link,
        snippet: item.snippet,
        source: new URL(item.link).hostname
      }));
      return res.json({ provider: 'serper', results });
    }

    // Honest fallback to Wikipedia public API when SERPER_API_KEY is not configured
    const wikiLang = language === 'ar' ? 'ar' : 'en';
    const wikiUrl = `https://${wikiLang}.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encodeURIComponent(query)}&format=json&srlimit=5`;
    const wikiRes = await fetch(wikiUrl);
    const wikiData = await wikiRes.json();
    const results = (wikiData?.query?.search || []).map(item => ({
      title: item.title,
      url: `https://${wikiLang}.wikipedia.org/wiki/${encodeURIComponent(item.title.replace(/ /g, '_'))}`,
      snippet: item.snippet.replace(/<[^>]+>/g, ''),
      source: `${wikiLang}.wikipedia.org`
    }));
    res.json({ provider: 'wikipedia_public', results });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

const PORT = process.env.PORT || 8080;
app.listen(PORT, () => {
  console.log(`MOHAMMED AI Backend running on port ${PORT}`);
});
