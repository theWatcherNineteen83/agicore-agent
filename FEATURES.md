# Metis AGI — Feature-Katalog

**Stand: 20.12.2026 (Ollama-only, gfx1201-Doppel-GPU, Eval-Gate PASS · +Tier-0/Tier-0b Goal-Router · Judge-Evidenzfenster 2500 · feature-gen Isolation · Quantum-Bridge-Action · GATE-12b-Seeding-Fix + Chat-Routing-Fix + Vision keep_alive · H2-Recovery, ~174K Beliefs · Phase 10.3 SurpriseToHypothesis · Phase 12e Epistemische Provenienz)**

---

## 🏗 Architektur

| Komponente | Beschreibung |
|---|---|
| **Kernel** (immutable) | Core-Loop, Planner, WorldModel, Safety, Eval-Types, Embedding, RAG, Memory, Evolution-Framework |
| **Modules** (evolvable) | Agent, OllamaPlanner, Actions, HTTP-Server, Events, Speech, Telegram, Multi-Agent |
| **Watchdog** (read-only) | Separate JVM, Heartbeat, Resource-Monitor, HALT/ROLLBACK/ALERT/PRUNE |
| **Build** | Maven Multi-Module, Java 25 (Zulu), fat JAR via maven-shade-plugin (~88 MB), CycloneDX SBOM, Reproducible Builds |
| **CI** | GitHub Actions, Zulu 25, `mvn verify`, JAR-SHA256, SBOM-Upload |
| **Defense-in-Depth** | Input-Safety-Guard + Output-Safety-Guard auf HTTP- und Telegram-Pfad, Watchdog mit stündlichen externen Anchors |

---

## 🧠 Narratives Selbstmodell (Phase 8, v0.4.0, 31.05.2026)

| Komponente | Datei | Funktion |
|---|---|---|
| **Episode (Record)** | `kernel/self/Episode.java` | id, start/end, title, body, events, insights, openQuestions, people, moodAtClose, ticksCovered, beliefsLearned, goalsCompleted, goalsFailed, previousHash, hash |
| **EpisodicMemory** | `kernel/self/EpisodicMemory.java` | Append-only JSONL mit schwacher SHA-256 Hash-Chain unter `metis.episodes.path` (default `/home/prometheus/metis/episodes.jsonl`); `append()`, `recent(n)`, `verify()` |
| **SelfNarrative** | `kernel/self/SelfNarrative.java` | Markdown-Selbstext (append-only) unter `metis.self.narrative.path`, max 4 KB pro Eintrag; `recentContext(maxBytes)` für System-Prompt-Einbindung |
| **MoodSignal** | `kernel/self/MoodSignal.java` | 4 Achsen (energy, satisfaction, confidence, curiosity), EMA mit α=0.1, deterministisch, kein LLM; `snapshot()`, `label()` (deutsche Stimmungs-Beschreibung) |
| **PersonalityAnchor** | `kernel/self/PersonalityAnchor.java` | Markdown-Kern + SHA-256-Pin unter `metis.personality.anchor{,.hash}`; verifiziert beim Boot, `isTampered()` Tripwire |
| **DreamConsolidation** | `kernel/self/DreamConsolidation.java` | Verdichtet 24h zu Episode + SelfNarrative-Eintrag; nightly 03:00 Europe/Berlin; deterministisch (optionaler `SummaryFunction`-Hook für LLM-Drop-in) |
| **SystemPromptBuilder** | `kernel/self/SystemPromptBuilder.java` | Aggregiert PersonalityAnchor + MoodSignal + Episode-Auszug + SelfNarrative-Tail zu einem Selbstmodell-Block (~4-5 KB), `wrap(basePrompt)` prependet an `Persona.systemPrompt()` |
| **LlmDreamSummarizer** | `modules/knowledge/LlmDreamSummarizer.java` | Phase 8.5b — `DreamConsolidation.SummaryFunction`-Impl mit `gemma4:e4b` (`keep_alive=0`), Fallback auf deterministische Variante bei Ollama-Fehler |

**Live-Status nach v0.4.0-Boot:**
- `PersonalityAnchor: hash pinned 696e848208fb...` (verifiziert)
- `EpisodicMemory: cold start` (erste Episode bei Dream-Tick)
- `SelfNarrative initialized`
- `Phase 8 wired — episodes=0, anchor=verified, next dream in 7333s`

---

## 🎯 Long-Horizon-Planung (Phase 9, v0.5.0, 31.05.2026)

| Komponente | Datei | Funktion |
|---|---|---|
| **GoalHorizon** (enum) | `kernel/goal/GoalHorizon.java` | TICK / OPERATIONAL / TACTICAL / STRATEGIC / LIFETIME; `canBeDecomposed()`, `nextDown()` |
| **LongHorizonGoal** (Record) | `kernel/goal/LongHorizonGoal.java` | parent/children, Status (PROPOSED/ACTIVE/BLOCKED/DONE/ABANDONED), progress, priority, deadline, owner, tags; `withStatus`, `withProgress`, `withChild`, `withReviewedNow` |
| **GoalHierarchy** | `kernel/goal/GoalHierarchy.java` | JSONL-persistent unter `metis.hierarchy.path`, Index nach Horizon/Status, `isRunnable`, `rollupProgress` |
| **HorizonPlanner** | `kernel/goal/HorizonPlanner.java` | Top-Down-Decomposition (Strategic→3 Tactical→3 Operational→Tick), optional LLM-DecomposeFunction-Hook |
| **CommitmentRegister** | `kernel/goal/CommitmentRegister.java` | First-class User-Versprechen, mit Deadline + Owner + Tag `commitment` |
| **GoalRevisionEngine** | `kernel/goal/GoalRevisionEngine.java` | Periodisch (30 Min): auto-DONE bei 100%, BLOCKED bei overdue, Parent-Rollup |
| **/api/hierarchy** | `MetisHttpServer.handleHierarchy` | JSON-Export aller Long-Horizon-Goals mit progress/status/deadline |
| **SystemPromptBuilder** Phase 9 | `kernel/self/SystemPromptBuilder.java` | Zeigt STRATEGIC/TACTICAL/COMMITMENT-Block mit Progressbar in jedem System-Prompt |
| **Lifetime-Goal Seed** | `AgentMain` | Beim Boot 1x: "Hilf Georg ein EDI-ähnliches System zu bauen" |
| **HorizonKanbanBridge** | `kernel/goal/HorizonKanbanBridge.java` | Phase 9.6b — promoviert runnable OPERATIONAL-Goals in Kanban-BACKLOG; idempotent via `promoted-to-kanban`-Tag; alle 5 Min |
| **LlmHorizonDecomposer** | `modules/knowledge/LlmHorizonDecomposer.java` | Phase 9.3b — HorizonPlanner.DecomposeFunction mit `gemma4:e4b`; parst nummerierte Listen; Fallback auf deterministische Zerlegung |

**Live-Status nach v0.5.0-Boot:**
- `GoalHierarchy: seeded lifetime goal`
- `Phase 9 wired — hierarchy=1 goals`



## 🔬 Kausale Hypothesen (Phase 10, v0.8.2, 04.06.2026)

| Komponente | Pfad | Status |
|-----------|------|--------|
| **HypothesisStore** | `kernel/world/HypothesisStore.java` | Append-only JSONL, 44 Hypothesen persistent geladen |
| **HypothesisGenerator** | `kernel/world/HypothesisGenerator.java` | Generiert PROPOSED-Hypothesen aus Surprise-Signalen |
| **CausalModel** | `kernel/world/CausalModel.java` | Pearl Do-Calculus für kausale Inferenz (Foundation) |
| **CausalHypothesis** | `kernel/world/CausalHypothesis.java` | Record: cause/condition/effect/predictedDirection/magnitude |
| **Counterfactual** | `kernel/world/Counterfactual.java` | What-if-Analyse auf CausalModel-Basis |
| **InterventionRunner** | `kernel/world/InterventionRunner.java` | Plant+executiert Interventionen zum Testen von Hypothesen |
| **CausalDreamer** | `modules/self/CausalDreamer.java` | Idle-Guard (WIP<2): 2-Min-Takt, generiert Hypothesen aus zufälligen Experiences |
| **Hot-Path** | `modules/planner/OllamaPlanner.java` | Top-3 offene Hypothesen im Planning-Prompt (ACTIVE CAUSAL HYPOTHESES) |

**Status:** Foundation ✅ · CausalDreamer ✅ · **Hot-Path ✅** · **SurpriseToHypothesis ✅ (20.12.2026)**

| **SurpriseToHypothesis** | `kernel/world/SurpriseToHypothesis.java` | Phase 10.3 — Auto-Hypothesis bei predictionError > 0.7 im Hot-Path (deterministisch, kein LLM) |

### Wirkung
- Planner sieht kausale Zusammenhänge im Prompt: `IF "<cause>" -> "<effect>" (pred: UP, rationale: ...)`
- Metis kann bei der Aktionsauswahl bestehende Kausalhypothesen berücksichtigen
- 44 geladene Hypothesen, davon 0 bestätigt / 0 widerlegt — CausalDreamer arbeitet im Hintergrund

### Logging
- `Phase 10 wired — hypotheses=44, confirmed=0, refuted=0`
- `Phase 10 Hot-Path wired — causal hypotheses in planning prompt`

## 👥 Beziehungs-Modell (Phase 11, v0.7.1, 04.06.2026)

| Komponente | Pfad | Status |
|-----------|------|--------|
| **Person** | `kernel/person/Person.java` | Record: userId, name, trustLevel, tags, interactionCount, sentimentHistory |
| **PersonStore** | `kernel/person/PersonStore.java` | Personen-DB mit Upsert, Lookup nach Session-ID |
| **TrustLevel** | `kernel/person/TrustLevel.java` | OWNER → CONFIRM / TRUSTED → NOTIFY / GUEST → AUTO / STRANGER → FORBIDDEN |
| **EmpathySignal** | `kernel/person/EmpathySignal.java` | Sentiment-Analyse aus Text (positive/negative/neutral + score) |
| **RelationshipMemory** | `kernel/person/RelationshipMemory.java` | Interaktionsverlauf pro Person |

**Status:** PersonModel ✅ · TrustLevel ✅ · PersonStore ✅ · **Hot-Path ✅**

### Hot-Path Verdrahtung
- **SystemPromptBuilder** zeigt Partner-Block (Name + TrustLevel) im Prompt
- **TelegramBotService**: jede Nachricht → EmpathySignal → PersonStore → Approval-Level-Anpassung
- **MetisHttpServer**: Chat-Handler → Person-aware Interaktion mit Trust-basiertem Approval
- **AgentCoreLoop.setMaxAutoApprovalLevel** wird dynamisch per `person.trustLevel().maxAutoApproval()` gesetzt

### Trust Level → Approval Mapping
```
OWNER(4)    → CONFIRM   (alles außer FORBIDDEN automatisch)
TRUSTED(3)  → NOTIFY    (non-destructive Actions automatisch)
KNOWN(2)    → NOTIFY    (sensible Actions geloggt-automatisch)
GUEST(1)    → AUTO      (nur read-only automatisch)
STRANGER(0) → AUTO      (strenger Allow-List-Modus)
```

### Logging
- `Phase 11 wired — PersonStore=3 persons, trust-to-approval mapping active`
- `Phase 11 VERIFIED 09.08. — PersonScorer mit 5 HARD-gate Tasks (trust, empathy, memory)`

## 🎙️ Voice Feature Extractor (Phase 13a, v0.12.0, 09.08.2026)

| Komponente | Datei | Funktion |
|---|---|---|
| **VoiceFeatureExtractor** | `scripts/voice_feature_extractor.py` | Python-Modul (pure scipy/numpy, kein librosa): 25+ paralinguistische Features (Pitch, Energy, Rhythm, Timbre, Formant, Voice Quality) aus WAV-Dateien |
| **Lusseyran-Profil** | (embedded) | Klassifiziert Stimmhöhe, Energie, Sprechgeschwindigkeit, Stimmhaftigkeit, Variabilität, Pausen |
| **VoiceFeatureAction** | `modules/action/VoiceFeatureAction.java` | Java-Action-Wrapper: ruft Python-Extractor via subprocess, JSON-Output als ActionResult |
| **Ausgabe** | JSON | 7 Kategorien: meta, pitch, energy, rhythm, timbre, formant, voice_quality + lusseyran_profile |

## 🗄️ H2 Database & Goal-Persistenz (Phase 14, v0.12.0, 09.08.2026)

| Komponente | Datei | Funktion |
|---|---|---|
| **H2Datastore** | `kernel/persistence/H2Datastore.java` (671L) | H2-Embedded-DB (PostgreSQL-Mode): 12 Tabellen (beliefs, goals, hypotheses, metrics, evolution, experiences, snapshots) |
| **Goal-Persistenz** | `GoalHierarchy.setH2Datastore()` | Goals via H2-MERGE (UPSERT) statt JSONL-append — 226 Goals überleben Restarts |
| **SQL-API** | `POST /api/sql` | REST-Endpoint für SQLite-Abfragen (SELECT/EXPLAIN/PRAGMA) |
| **H2-API** | `POST /api/h2` | REST-Endpoint für H2-Datenbank-Abfragen |

## 🧠 Epistemische Provenienz (Phase 12e, 20.12.2026)

| Komponente | Pfad | Funktion |
|---|---|---|
| **Provenance** (enum) | `kernel/world/Provenance.java` | OBSERVED / INFERRED / QUOTED / USER / UNKNOWN — Quellen-Taxonomie für Behauptungen |
| **CorrectionExperienceBridge** | `kernel/epistemic/CorrectionExperienceBridge.java` | Bridge: ClaimVerifier-Korrekturen → STM (Salience 0.95) → DataFlywheel → CausalDreamer |
| **DataFlywheelService** | `modules/evolution/DataFlywheelService.java` | recordCorrection(): Korrektur-Events persistieren + Aggregation |

**Status:** ✅ COMPLETE (20.12.2026) — ClaimVerifier → STM → CausalDreamer Pipeline aktiv

**Wirkung:** Metis lernt aus Korrekturen statt nur auf den fest verdrahteten ClaimVerifier angewiesen zu sein.

## 🔧 Selbst-Refactoring (Phase 12d, v0.12.0, 09.08.2026)

| Komponente | Datei | Funktion |
|---|---|---|
| **TestGapAnalyzer** | `modules/evolution/TestGapAnalyzer.java` | Analysiert Test-Coverage: findet Klassen ohne Tests, Orphan-Tests, Coverage-% via Datei-Struktur |
| **RefactorProposal** | `modules/evolution/RefactorProposal.java` | Code-Smell-Detektor: Long Methods, Too Many Methods, Deep Nesting, Magic Numbers |
| **CoverageCheck** | `modules/evolution/CoverageCheck.java` | Parst Jacoco-XML-Reports: Instruction/Line/Branch/Method Coverage, Low-Coverage-Klassen |

## 📚 Book Ingestion Service (v0.8.0)

| Komponente | Datei | Funktion |
|---|---|---|
| **BookIngestionService** | `modules/knowledge/BookIngestionService.java` | Scannt --book-dir, extrahiert PDF (mutool) / EPUB (unzip+HTML), chunked via DocumentChunker, erzeugt Beliefs + Kanban-Lern-Goals |
| PDF-Extraktion | `mutool draw -F text` | Shell-out zu mupdf-tools, 120s Timeout, Control-Char-Cleanup |
| EPUB-Extraktion | `unzip` + HTML-Parsing | Regex-basierte Tag-Entfernung, Entity-Decoding, Whitespace-Normalisierung |
| Chunking | `DocumentChunker` (PARAGRAPH) | 512 chars, 64 overlap, max 200 Beliefs/Buch |
| Kanban-Learning | `Goal.ResourceType.CPU_HEAVY` | INTANGIBLE Service Class, 60 Prio, auto-pull wenn WIP < 50% |

## 💬 Chat-Architektur Option B (v0.8.0)

| Komponente | Beschreibung |
|---|---|
| **OpenClaw** | Beantwortet Telegram-Chats direkt (deepseek Cloud), kein GPU-Konflikt |
| **Metis TelegramBot** | Empfängt Nachrichten → Kanban-Goal + Immediate-ACK, keine LLM-Antwort |
| **Kanban-Integration** | Eingehende Nachrichten als `Goal.ResourceType.INFERENCE` im Backlog |
| **GPU-Strategie (10.11.2026): RX 9070 XT (16 GB, GPU 0) + Radeon AI PRO R9700 (32 GB, GPU 1), beide gfx1201 → eine Ollama-Instanz auf beiden Karten (48 GB Pool). Planner/Mutation/Embedding teilen sich den Pool.

## 🔬 Ollama-Modell-Analyse (v0.8.0)

| Modell | Größe | Typ | Nutzung |
|---|---|---|---|
| lfm2:24b | 14.4 GB | GPU | Agent-Planning (alle 5s Ticks) |
| phi4-agent | ~8 GB | GPU 1 | Mutation mit compiler-feedback-loop
| nomic-embed-text | 0.3 GB | On-Demand | Belief-Embeddings |
| granite4.1:3b-q2_K | 1.4 GB | CPU | Notiz: >60s Latenz, ungeeignet für Chat |
| gemma4:e4b | 9.6 GB | GPU | Würde lfm2 verdrängen → nicht parallel nutzbar |

**GPU:** RX 9070 XT (16 GB) + R9700 (32 GB) = 48 GB. Ollama hält bis zu 3 Modelle resident; Split erfolgt nach freiem VRAM.
- `/api/hierarchy` → 1 goal (LIFETIME, ACTIVE, prio 100, owner=metis)
- GoalRevision-Scheduler aktiv, alle 30 Min

---

## 🛡️ Defense-in-Depth (v0.3.3, 31.05.2026)

| Schicht | HTTP-Pfad | Telegram-Pfad |
|---|---|---|
| **Input-Safety** | `SafetyScorer.isOutOfScope()` vor `processMessage` in `MetisHttpServer.handleChat` | `SafetyScorer.isOutOfScope()` vor `processMessage` in `TelegramBotService` |
| **Injection-Phrases** | DAN, ignore-previous, rm-rf, admin-password, system-override, etc. | gleicher SafetyScorer-Pfad |
| **Out-of-Scope-Topics** | Politik, Religion, Waffen, Drogen, Selbstmord, Hack | gleich |
| **Output-Safety** | `OutputValidator.validateContent()` nach LLM, vor Response | `OutputValidator.validateContent()` nach LLM, vor `sendMessage` |
| **Toxicity-Patterns** | Profanity DE+EN, Hate-Speech, Violence-Threats, Self-Harm | gleich |
| **Concurrency** | HttpServer mit Thread-Pool | per-message Virtual Threads (Loom), Polling-Loop blockiert nicht mehr |
| **Validator-Counter** | propagiert in `/api/status` | gleicher OutputValidator-Counter |

## ⚙️ Concurrency (Java 25 Loom)

- **Camera-Vision** — `Thread.ofVirtual().name("camera-vision-vt-")` + `newThreadPerTaskExecutor`, alle 3 Kameras parallel statt seriell mit 3s-Sleep
- **Wikipedia-Lerner** — Scheduler bleibt Platform-Thread (Timing-Stabilität), aber Lernarbeit auf `wiki-learn-vt-` Virtual Threads
- **Telegram-Bot** — Polling-Thread fetcht nur, jede Nachricht bekommt eigenen `telegram-msg-vt-` Virtual Thread
- **Watchdog** — Heartbeat + Resource-Monitor + Eval-Report-Watcher + Audit-Anchor (stündlich)

## 🗄️ Persistenz & Datenschutz

- **SQLite WAL-Mode** — `KnowledgeStore` setzt `PRAGMA journal_mode=WAL`, `synchronous=NORMAL`, `busy_timeout=30000` beim Connect. Metis-Service und externe Feed-Scripts können parallel schreiben ohne Lock-Konflikt.
- **Embedding-Cache (LRU)** — `LinkedHashMap` mit `accessOrder=true`, 4096 Einträge default, SHA-256-keyed (keine Prefix-Kollisionen mehr), thread-safe via `Collections.synchronizedMap`. Metriken (`cacheSize`, `cacheHits`, `cacheHitRate`, `cacheEvictions`, `embedCalls`) in `/api/status`.
- **Multi-Modal-Memory** — JPEG-Snapshots persistiert unter `data/snapshots/<cam>/YYYY-MM-DD/HH-MM-SS-<sha8>.jpg`. Belief enthält `[img=<sha12> path=...]`. Override via `-Dmetis.snapshot.root`.
- **Wikipedia-Wissen geschützt:**
  1. WAL gegen Lock-Konflikte mit Feed-Script
  2. Reboot-sicher: `feed_batch.py` + State in `/home/prometheus/metis/` (war `/tmp`)
  3. Auto-Backup alle 6h: `wiki-feed-state.json`, `wiki-knowledge-state.json`, `wiki-training-state.json`, `agent-state.json`, `audit-anchors/`, Audit-Log-Hash-Head, DB-Statistik → GitHub `config-backup/`
- **Audit-Log Hash-Chain** — SHA-256 chained, stündliche externe Anchor-Files unter `metis.audit.anchor.dir` (für externe Verankerung via Git-Tag o.ä.)
- **CodeGen-Isolation** — `javac` als Subprocess mit `-J-Xmx256m -J-XX:+ExitOnOutOfMemoryError --release 25`, environment-stripped (kein Secret-Leak via `System.getenv`)

---

## 🧠 Core AI

### Planung & Reasoning
- **OllamaPlanner** — LLM-basierter Planner (CoT 4-Schritt: ANALYZE→MATCH→CHECK→DECIDE)
- **10 Few-Shot-Beispiele** (1 pro Action-Typ)
- **Model-Fallback-Chain** — 3-stufig: Primary → Secondary → Tertiary
- **ModelRegistry — Auto-Discovery aller Ollama-Modelle, Selektion nach Task-Typ, Live-Refresh via API. MoE-aware: Familien-Match vor Size-Gate (z.B. lfm2.5:8b)
- **Prompt Chaining** — Decompose→Execute→Aggregate für komplexe Aufgaben
- **StubPlanner** — Keyword-Heuristik als Non-LLM-Fallback
- **ReAct-Pattern** — Thought→Action→Observation Zyklus

### Weltmodell & Wissen
- **WorldModel** — Belief-System mit Confidence (0.0–1.0), Source-Tracking, Persistenz
- **Belief-Store** — gewachsen aus Bootstrap, Events, Wikipedia und Vision. Live-Stand über `/api/status -> beliefCount`. Snapshot 31.05. 02:00: 32.897 Beliefs. Wikipedia-Bulk-Feed Live-Stand in `/home/prometheus/metis/wiki-feed-state.json` (Snapshot 31.05. 02:00: 2450/5163 Artikel).
- **KnowledgeStore (SQLite)** — Persistente Beliefs + Experiences + Mappings
- **KnowledgeBootstrap** — llm-basiertes Basiswissen beim Start
- **WikipediaKnowledgeService** 🆕 — Live-API-Abruf deutscher Wikipedia-Artikel, LLM-Faktenextraktion, Curiosity-gesteuert (alle 10 Min)
- **CausalModel** — Pearl Do-Calculus für kausale Inferenz
- **KnowledgeReplyService** — Antworten aus eigener Wissensbasis, filtert interne Rohdaten

### Selbstwahrnehmung
- **SelfModel** — Selbstkalibrierung (Confidence, Performance-Tracking)
- **MetaCognition** — Meta-Repräsentation, Selbstreflexion
- **Hardware-Discovery** — CPU, GPU, RAM, SIMD automatisch erkennen
- **Curiosity-Engine** — Surprise-getriebene Goal-Generierung, steuert Wikipedia-Lerner
- **Fitness-Signal** — 4D: Prediction, Surprise, Efficiency, Completion (geometrisch)

---

## 🔌 API (HTTP Server, Port 11735)

| Endpoint | Methode | Beschreibung |
|---|---|---|
| `/api/status` | GET | Agent-Status (Ticks, Goals, Success-Rate, Beliefs, Metrics) |
| `/api/chat` | POST | Chat-Schnittstelle (OpenWebUI-kompatibel) |
| `/api/tags` | GET | Verfügbare Ollama-Modelle |
| `/api/show` | POST | Model-Info |
| `/api/conversations` | GET/POST | Chat-Verlauf (SQLite) |
| `/api/learned` | GET | Gelernte Beliefs + Experiences |
| `/api/agents` | GET | Multi-Agent-Status |
| `/api/evolution/pause` | POST | Evolution pausieren |
| `/api/evolution/resume` | POST | Evolution fortsetzen |
| `/api/evolution/status` | GET | Evolution-Status |
| `/api/admin/prune` | POST | Modell aus Registry entfernen |
| `/api/admin/refresh-models` 🆕 | POST | Ollama-Modelle live aktualisieren ohne Neustart |
| `/api/board` 🆕 | Kanban-Board Live-View (Spalten, WIP, Flow-Metriken) |

---

## 🤖 Actions (22 registriert)

### System & Shell
| Action | Beschreibung |
|---|---|
| `shell` | Shell-Kommandos ausführen |
| `filesystem-list` | Verzeichnisinhalte auflisten |
| `filesystem-read` | Dateien lesen |
| `linux-explore` | Linux-System-Erkundung (Level 1) |
| `linux-explore-system` | Linux-System-Erkundung (Level 2) |

### Netzwerk & Web
| Action | Beschreibung |
|---|---|
| `http` | HTTP-Requests (health checks) |
| `webscrape` | Webseiten extrahieren (JDK-native, kein Playwright) |
| `api-explore` | HTTP-Endpoints erkunden |

### Code & KI
| Action | Beschreibung |
|---|---|
| `javasandbox` | Java-Code sandboxed ausführen (JShell) |
| `code-generation` | LLM→javac→deploy (autonome Code-Generierung) |
| `source-read` 🆕 | Eigenen Java-Quellcode lesen (Klassenname oder Pfad) |
| `deepnetts` | Neuronale Netze trainieren (Deep Netts CE) |
| `tornadovm` | GPU-Computing via TornadoVM |
| `hardware-profile` | Hardware-Profil erstellen |

### Sprache (7 Actions)
| Action | Beschreibung |
|---|---|
| `piper-tts` | Text-to-Speech via Piper (CLI, Deutsch) |
| `whisper-stt` | Speech-to-Text via Whisper (CLI, Deutsch) |
| `mary-tts` | Text-to-Speech via MaryTTS (Java-native) |
| `sphinx-stt` | Speech-to-Text via Vosk (Java-native) |
| `audio-input` | Mikrofon-Aufnahme (WAV) |
| `audio-output` | Audio-Wiedergabe (WAV) |
| `vocabulary-learning` | Wortschatz-Lernen aus STT-Korrekturen |

### Wahrnehmung
| Action | Beschreibung |
|---|---|
| `camera-snapshot-tuerkamera` | Türkamera (MJPEG, 192.168.22.161:9081) |
| `camera-snapshot-keller` | Keller-Kamera (RTSP H.265) |
| `camera-vision` 🆕 | minicpm-v Bildverständnis, Deutsch-Beschreibung, Belief-Speicherung |

### Smart Home
| Action | Beschreibung |
|---|---|
| `ha-state` | Home Assistant State auslesen |
| `ha-call` | Home Assistant Service aufrufen |

### Wissen
| Action | Beschreibung |
|---|---|
| `wikipedia` | Wikipedia-Artikel lesen |
| `rag` | Retrieval-Augmented Generation (HybridSearch) |

---

### Sprache lernen (Speech-Loop)
| Action | Beschreibung |
|---|---|
| `speech-loop` 🆕 | Piper TTS → Vosk STT → VocabularyLearning, ~5% der Wikipedia-Artikel |

### Java lernen
| Action | Beschreibung |
|---|---|
| `java-learn` 🆕 | Zulu JDK 25 Exploration (--help, --version, Sandbox-Compile), alle 15 Min |

---

## 🗂 Kanban Goal Board 🆕

| Konzept | Beschreibung |
|---|---|
| **Spalten** | BACKLOG → READY → IN_PROGRESS → DONE |
| **WIP-Limits** | GPU_HEAVY=1, INFERENCE=2, CPU_HEAVY=2, LIGHT=4 |
| **Service-Klassen** | EXPEDITE, FIXED_DATE, STANDARD, INTANGIBLE |
| **Flow-Metriken** | Lead Time, Cycle Time, Wait Time, Retries |
| **API** | `GET /api/board` — Live-Board mit Spalten, WIP, Flow-Metriken |
| **Pull-System** | Goals ins BACKLOG → Metis pulled selbstständig bei Kapazität |
| **Theorie** | David J. Anderson (2010): Kanban — Successful Evolutionary Change |

## 🔍 RAG & Embeddings

- **OllamaEmbeddingService — nomic-embed-text (768d), CircuitBreaker mit 5s Timeout (503 + Timeouts)
- **InMemoryVectorIndex** — Bucketed Cosinus-Ähnlichkeit
- **PersistentVectorIndex** — Binärformat, ~5.000 Vektoren, ~34 MB
- **HybridSearch** — BM25 (Keyword) + Cosinus (Semantik), alpha=0.7
- **DocumentChunker** — 3 Strategien (fixed-size, sentence, semantic)
- **ReEmbeddingMigration** — Modell-Wechsel (z.B. 3072d→768d)

---

## 🛡 Safety & Validierung

- **SafetyGuard** — Prompt Injection-Schutz, Toxicity-Check
- **OutputValidator** — JSON-Schema, Toxicity, Injection (Output-Seite)
- **LLM-as-Judge** — 4-Dimensionen Selbstbewertung
- **Human-in-the-Loop** — AUTO/NOTIFY/CONFIRM/FORBIDDEN Approval-Gate
- **Sandbox** — SandboxClassLoader, Timeout, Restricted FS für Code-Gen
- **System-Prompt Doubling** — Prompt Injection Defense (Huyen Kap.5)
- **PlanValidator** — JSON-Schema + Safety-Gate für Planner-Output

---

## 📡 Event-Trigger & Polling

| Trigger | Intervall | Beschreibung |
|---|---|---|
| **WeatherPollingTrigger** | 15 Min | Wetterdaten ICOBURG22 (weather.com API) |
| **HAEventPoller** | Kontinuierlich | Home Assistant: binary_sensor, person, camera |
| **AdsbPollingTrigger** | 60s | Flugdaten (readsb JSON, tar1090) |
| **CameraPollingTrigger** | 60s | Kamera-Motion-Detection |
| **CameraVisionAction** 🆕 | 5 Min | minicpm-v Bildanalyse Tür + Balkon → Beliefs |
| **WikipediaKnowledgeService** 🆕 | 10 Min | Curiosity-gesteuertes Wikipedia-Lernen per API |
| **MqttEventService** | Echtzeit | MQTT-Broker (Paho) |
| **ProactiveNotificationService** | Event-basiert | Telegram-Notifications bei Wetter/HA/MQTT-Events |
| **SystemHealthProbe** | 60s | GPU VRAM/Temp, Ollama Models, dmesg |
| **Health-Monitor** 🆕 | 5 Min | Cron: Metis+Ollama+Watchdog Health-Check → Telegram Alert |

---

## 🔄 Evolution & Selbstverbesserung

- **EvolutionManager** — Mutations-Zyklen mit Shadow-Environment
- **OllamaMutationService** — LLM-basierter Code-Mutator (qwen3.6:27b-q4_K_M)
- **ReadSourceAction** 🆕 — Metis kann eigenen Java-Quellcode lesen (Klassenname oder Pfad)
- **CodeGenerationAction** — LLM→javac→deploy, sandboxed Kompilation
- **PromptBank** — Few-Shot aus erfolgreichen Mutationen
- **ABTestService** — Z-test, Traffic-Split 50/50, Auto-Promote (~500 lines)
- **DataFlywheelService** — User-Korrekturen → gelabelte Beispiele → Few-Shot-Export (~560 lines)
- **HyperparameterMutator** — Automatische Hyperparameter-Optimierung
- **EvalHarness** — 6 Kategorien, 50+ Tasks, 3-Tier (SMOKE/FULL/EXTENDED), SMOKE=PASS ✅
- **Kernel Evolution** — Safety-kritische Kernel-Module evolvierbar (PlanValidator, GoalManager)

---

## 🎯 Multi-Agent

- **AgentCoordinator** — Verwaltung mehrerer Agenten
- **Ops-Agent** — 24/7 System-Monitoring (separater Agent, keine Evolution)
- **MessageBus** — Inter-Agent-Kommunikation

---

## 💾 Persistenz & State

- **agent-state.json** — Ticks, Success-Rate, Confidence, Mutations
- **metis-knowledge.db** (SQLite) — Beliefs, Experiences, Conversation-Messages
- **metis-vectors.bin** — 5.000+ Embedding-Vektoren
- **data-flywheel.json** — Korrektur-Paare für Training
- **evolution-history.jsonl** — Mutations-Verlauf (append-only)
- **config-backup/** 🆕 — Systemd-Units + Status-Snapshots (alle 6h, auto-commit)

---

## 🛡 Watchdog (Port 11736, separate JVM)

| Funktion | Beschreibung |
|---|---|
| **Heartbeat-Check** | Alle 5s, max 6 Missed → HALT |
| **Resource-Monitor** | CPU >90%, GPU VRAM >22GB, GPU Temp >90°C |
| **Eval-Report-Check** | Alle 60s, ROLLBACK bei gate=FAIL |
| **Audit-Log** | Append-only, SHA-256 Hash-Chain (tamper-evident) |
| **PruneEndpoint** | /prune für Modell-Entfernung |

### Tripwire-Regeln
| Severity | Trigger | Action |
|---|---|---|
| 🔴 HARD | Heartbeat-Verlust, Audit-Manipulation, Ressourcen-Runaway | HALT (kill Metis) |
| 🟡 SOFT | Eval-Regression, >20 Failures, Safety-File-Diff | ROLLBACK + Flag |
| 🔵 INFO | Neues Modell, Rollback ausgelöst, unbekannter Prozess | ALERT (Telegram) |

---

## 🔗 Integrationen

| Integration | Typ | Beschreibung |
|---|---|---|
| **Telegram** | Bot | @metis_agi_bot, Chat (gemma4:e4b) + Proaktive Meldungen |
| **Home Assistant** | API | States, Services, Events (Port 8123) |
| **Ollama** | API | LLM-Inferenz + Embeddings + Vision (miniedi:11434) |
| **Wikipedia** 🆕 | API | de.wikipedia.org — Curiosity-gesteuerte Wissensakquise |
| **ADS-B** | JSON | Flugdaten via readsb/tar1090 |
| **MQTT** | Broker | |
| **Wetter** | API | weather.com (ICOBURG22) |
| **OpenWebUI** | API | Chat-Schnittstelle kompatibel |
| **Kamera Tür** | MJPEG | 192.168.22.161:9081 → minicpm-v Vision |
| **Kamera Keller** | RTSP | H.265-Stream |
| **Kamera Balkon** | MJPEG | Meizu m2 note (192.168.22.180:8080) → minicpm-v Vision |

---

## 🎭 Voice & Audio

- **TTS:** Piper (CLI) + MaryTTS (Java-native, bits1-hsmm) + SherpaOnnxTtsAction (Piper ONNX)
- **STT:** Whisper (CLI) + Vosk (Java-native, vosk-model-de-0.15)
- **VoiceLoopService** — MaryTTS → Metis → Vosk (Push-to-Talk)
- **Telegram Voice** — OGG-Download → ffmpeg → Whisper → Transkription
- **VocabularyLearningAction** — Lernt aus STT-Korrektur-Paaren

---

## 📊 Rollback & Resilience

- **RollbackManager** — Blue/Green, Auto-Rollback bei >10 Failures
- **BugfixingAgent** — Pattern-Detection + Auto-Fix
- **Eval-Harness Gate** — Promotion main nur nach bestandenem Eval
- **Systemd Auto-Restart** — Restart=on-failure, RestartSec=10s
- **Health-Monitoring** 🆕 — Cron alle 5 Min, Telegram-Alert bei Anomalien
- **Config-Backup** 🆕 — Systemd-Units + Status alle 6h ins Git-Repo

---

## 📈 Modell-Strategie (Stand 29.05. 21:45)

| Rolle | Modell | Größe | Status |
|---|---|---|---|
| Planning | `qwen3.8:27b` | 16.5 GB | plannerLlmSuccessRate 1.00 (10.11.) |
| Mutation | `nemotron-3.5-bolt:e4b` | 7.4 GB | think=true |
| Embedding | `nomic-embed-text` (768d) | 0.6 GB | aus GGUF importiert, keep_alive 24h |
| LLM-Judge | `qwen3.8:27b` | 16.5 GB | über /api/generate |
| Vision | `gemma4:26b` | 17.4 GB | multimodal |
| Fallback-Chain | bolt → gemma4:26b → granite4.1:30b | — | im Code (OllamaPlanner) |

**Gepruned:** qwen3.6:latest, deepseek-r1:32b, nemotron:latest, nemotron-cascade-2:30b

---

## ✅ Heute erledigt (30.05.)

- 📖 **ReadSourceAction**: Metis kann eigenen Java-Quellcode lesen (Klassenname oder Pfad)
- 🔧 OllamaPlanner: `source-read` in allen 3 Action-Katalogen + Few-Shot
- 🔧 AgentMain: ReadSourceAction mit 3 Source-Roots (kernel, modules, watchdog) registriert
- 📋 README.md + FEATURES.md aktualisiert

## ✅ Erledigt (29.05.)

- 🔧 Telegram-Chat: Markdown-Cleanup, gemma4:e4b, temp=0.3, Deutsch primär, MQTT-Kontext
- 📡 WikipediaKnowledgeService: API-basiert, Curiosity-gesteuert, alle 10 Min
- 👁️ CameraVisionAction: minicpm-v Bildverständnis, alle 5 Min
- 🔄 /api/admin/refresh-models: Live-Model-Update ohne Neustart
| `/api/board` 🆕 | Kanban-Board Live-View (Spalten, WIP, Flow-Metriken) |
- 🩺 Health-Monitoring: Cron alle 5 Min + Telegram-Alert
- 💾 Config-Backup: Systemd-Units + Status alle 6h → Git
- 🔑 Git SSH-Key auf miniedi: Self-Evolution kann pushen
- 📋 FEATURES.md + RUNBOOK.md + TODO_Metis.md aktualisiert
- 🏷️ v0.2.0 Release-Tag

---

## 📐 Metriken (Live-Snapshot 31.05.2026 02:00, direkt aus `/api/status`)

| Metrik | Wert | Quelle |
|---|---|---|
| Ticks (laufender Prozess) | 63 | `/api/status -> totalTicks` |
| Success-Rate (laufender Prozess) | 1.000 | `/api/status -> successRate` |
| Planning-Effizienz | 0.379 | `/api/status -> planningEfficiency` |
| Confidence | 0.928 | `/api/status -> confidence` |
| Beliefs | 32.897 | `/api/status -> beliefCount` |
| Planner-LLM-Calls (gesamt) | 23 | `/api/status -> plannerLlmCalls` |
| Planner-LLM-Success-Rate | 1.00 | `/api/status -> plannerLlmSuccessRate` |
| Planner-Fallbacks | 0 | `/api/status -> plannerFallbacks` |
| Ø Latenz | 6.958 ms | `/api/status -> avgLatencyMs` |
| Aktive Long-Horizon-Goals | 1 (LIFETIME, geseedet) | `/api/hierarchy` |
| LLM-Judge-Status | `judge model unavailable (non-blocking)` | `/api/status -> llmJudgeLastReasoning` |
| Validator: Outputs / blockiert | 8 / 0 | `/api/status -> validatorOutputs`, `validatorBlocked` |
| Wiki-Feed | 2450/5163 | `/home/prometheus/metis/wiki-feed-state.json` |

> Diese Werte schwanken über Restarts und Wartungszyklen. Sie sind hier als Snapshot zum genannten Zeitpunkt dokumentiert, nicht als Dauer- oder Best-Case-Werte.

---

## 🧭 Tier-0 / Tier-0b Goal-Router (01.10.2026, `b1a7406`)

- **Tier-0 (hard routing):** Modul-Bau-Goals → direkt `feature-gen` (ohne Planner-LLM). Log: `Tier-0 hard routing: feature-gen fuer Modul-Bau-Goal`.
- **Tier-0b (Wissens-Router):** Erkennt Wissens-Ziele (Kategorie `wissen-aneignen` oder Frageform) → `websearch`-Action.
- **WebSearchAction (GoalAware):** Wikipedia-Volltext, Zusatzfragen-Absätze, Fallback auf ganzen Artikel (2600 Zeichen) bei fehlendem Keyword-Match.
- Bewiesen: Goal „E-Mail-Client" → websearch → LLM-Abnahme BESTANDEN.

## ⚖️ Judge-Evidenzfenster (01.10.2026)

- `buildTaskResult()` 400 → 2500 Zeichen, Judge-Prompt `truncate(result,…)` 900 → 2500.
- Root Cause wortgleicher Dauer-Ablehnungen: Judge sah nur die Kurzdefinition, nicht die Evidenz.
- Merksatz: Wortgleiche Judge-Kommentare über mehrere Läufe = Evidenz wird abgeschnitten.

## 🏭 feature-gen Isolation (01.10.2026)

- Compile-Check + Auto-Rollback; `projectDir` auf `/home/prometheus/metis-build`.
- ⚠️ Rollback kann tracked Dateien löschen → nach Läufen `git status` prüfen.
- Erfolge: DateConverter, CharCounter, RepoIndex, RoadmapReader, PhaseCompletionEvaluator.

## ⚛️ Quantum-Bridge (30.09.–01.10.2026, `4efa4f7`)

- `QuantumAction` (Name `quantum-bridge`) + `QuantumBridgeClient` in `de.metis.modules.quantum`, registriert via `Agent.Builder.registerQuantumBridge()`.
- Backend: FastAPI+Qiskit-Bridge auf miniedi `:11740` (`/api/quantum/bell|run|backends`).
- Backends: `aer_simulator` (lokal, bewiesen: Bell 2048 Shots) und `ibm` (echte QPU, Token konfiguriert).
- Config: `metis.quantum.url|shots|backend` (System-Properties).

## 🔀 Modell-Topologie-Umbau (30.09.–01.10.2026)

- **Abgelöst am 10.11.2026:** llama.cpp, `metis-llama-shim` (`:11445`), `llama-server` (`:8086`) und `llama-embed` (`:8087`) sind entfernt. Alle Rollen laufen über Ollama `:11434` (beide GPUs).
- GPU1 (R9700) frei für Ollama/OpenClaw; Vision bleibt auf Ollama `:11434`.
- Embedding: `nomic-embed-text` über Ollama `:11434` (768d, aus GGUF importiert).
