# AI Log Triage Assistant
A Java REST service that reads login events, detects attacks and explains each alert with an LLM.
Built with AI assistance. Plain Java 21, no external libraries.

## Run (JDK 21)
Windows: `run.bat test`, then `run.bat`. Linux/macOS: `sh run.sh test`, then `sh run.sh`.

    curl -X POST --data-binary @sample/events.csv http://localhost:8080/events
    curl "http://localhost:8080/alerts?severity=CRITICAL"

In Windows PowerShell type `curl.exe` instead of `curl`.
## Free AI summaries (pick one)
- **Google Gemini (free tier):** get a key at aistudio.google.com/apikey, then in PowerShell:
  `$env:GEMINI_API_KEY="your-key"` and run `.\run.bat`. Optional: `$env:GEMINI_MODEL="model-id"` (see AI Studio rate-limit page).
- **Ollama (free, local, no key):** install Ollama, run `ollama pull llama3.2`, then `$env:OLLAMA_MODEL="llama3.2"`.
- `ANTHROPIC_API_KEY` also works (paid). With nothing set, a template summary is used.

## Read the code in this order
Event, Alert, Detector, App, Summarizer, Tests.

## Be ready to explain
- Why a HashMap by IP? All events of one source are checked together.
- Why a Deque? It is the sliding window: old failures leave the front, new ones join the back.
- Time complexity? O(n log n) for sorting; the brute-force window scan is O(n).
- Why CopyOnWriteArrayList? Several request threads share the alert list.
- What if the AI call fails? Detection still works and the template summary is returned.

## Limits and next steps
Alerts are kept in memory and each request is analysed on its own.
Next: Spring Boot, MySQL, JUnit, authentication.
