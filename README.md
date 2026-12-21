# AI Log Triage Assistant

A Java REST service that reads login events, detects attacks and explains each alert with an LLM.

## Features
- Detects **brute force attempts**, **successful brute force** and **password spray** from login logs
- Sliding-window detection using a HashMap and a Deque
- REST API to submit events and query alerts by severity
- AI-written alert summaries with Ollama (local) or Google Gemini, with a plain-text fallback if the AI call fails
- Plain Java, no external libraries

## Detection Rules
| Rule | Condition | Severity |
|---|---|---|
| Brute force succeeded | Successful login after 5 or more failures within 5 minutes from one IP | CRITICAL |
| Brute force attempt | 5 or more failed logins within 5 minutes from one IP | HIGH |
| Password spray | Failed logins against 3 or more users from one IP | MEDIUM |

## Requirements
JDK 21 or newer

## Run
Windows: `run.bat test`, then `run.bat`
Linux/macOS: `sh run.sh test`, then `sh run.sh`

The server starts on `http://localhost:8080`.

## API
| Method | Endpoint | Description |
|---|---|---|
| POST | `/events` | Submit login events (CSV lines) and get detected alerts |
| GET | `/alerts` | List stored alerts |
| GET | `/alerts?severity=CRITICAL` | Filter alerts by severity |
| GET | `/health` | Health check |

Event format: `time,user,ip,action,outcome`

    2026-12-01T10:00:00Z,amit,10.0.0.9,LOGIN,FAIL

Example (in Windows PowerShell use `curl.exe`):

    curl -X POST --data-binary @sample/events.csv http://localhost:8080/events
    curl "http://localhost:8080/alerts?severity=CRITICAL"

## AI Summaries
Set one of these before starting the server. With none set, a template summary is used.

- **Ollama (free, local):** `ollama pull llama3.2:3b`, then `$env:OLLAMA_MODEL="llama3.2:3b"`
- **Google Gemini (free tier):** `$env:GEMINI_API_KEY="your-key"`, optional `$env:GEMINI_MODEL="model-id"`
- **Anthropic Claude (paid):** `$env:ANTHROPIC_API_KEY="your-key"`

## Limitations and Next Steps
Alerts are stored in memory and each request is analysed independently.
Planned: Spring Boot, MySQL storage, JUnit, API authentication.