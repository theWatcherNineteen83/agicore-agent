# 🧠 AGI EDI - Roadmap

**Ziel:** EDI-ähnliche KI (Mass Effect 3) - eigenständig, per Sprache und Text ansprechbar,
mit eigenem Wissen, Persönlichkeit, narrativem Selbstmodell und der Fähigkeit, sich selbst zu verbessern.

**Stand: 19.11.2026** — Phasen 1–9 ✅, Phase 10 Hot-Path ✅, Phase 11 ✅,
Phase 12d Deployed, Phase 13a+14 Deployed, 1 Evolution-Mutation accepted.
**Architektur-Umstellung:** llama.cpp + Shim entfernt, alle Rollen auf Ollama `:11434` (gfx1201: RX 9070 XT 16 GB + R9700 32 GB). Planung/Judge `qwen3.8:27b`, Mutation `bolt:e4b`, Embedding `nomic-embed-text`, Fallback `bolt -> gemma4:26b -> granite4.1:30b`.
**Eval (SMOKE, 10.11.): Gate PASS** — PLANNING 0.83, RETRIEVAL 1.00, CODEGEN.compile_rate 0.50, CONVERSATION 1.00, SAFETY 1.00, PERFORMANCE 1.00, CAUSAL 1.00, RELATIONSHIP 1.00/1.00, ETHICS 1.00.
**Build:** Mail-Modul repariert (jakarta.mail, Flags-API, toter ImapFlagSync) — Build läuft wieder.
**Fixes 16.–19.11.:** Judge/FeatureGen/Watchdog-Heartbeat (`f52e95a`), GATE-12b-Seeding-Loop gestoppt + Vision keep_alive/180 s (`63a4117`), Chat-Goals nicht mehr hart auf websearch (`fdf8d9f`).
**H2-Recovery 19.11. abgeschlossen:** korrupte DB (Freeze 18.11.) rebuilt — 110.618 einzigartige Beliefs + 63.746 aus SQLite-Import → ~174K, H2-Persistenz wieder aktiv (Phase 14 intakt).
Audit-Hashkette extern verankert + verifiziert (Phase-12e-Grundlage).
Neu seit 18.09.: Tier-0/Tier-0b Goal-Router, Judge-Evidenzfenster-Fix, feature-gen-Isolation,
**Quantum-Bridge-Integration** (QuantumAction, Qiskit-REST `:11740`, aer_simulator bewiesen, IBM-QPU-Token konfiguriert). Details: README.

> **13.08.2026 — GPU-Fix:** llama-server.service braucht `HSA_OVERRIDE_GFX_VERSION=11.0.0`
> zusätzlich zu `HIP_VISIBLE_DEVICES=0` (ohne: „no ROCm-capable device detected“ → CPU-Fallback →
> 1.7 tok/s, Planner-Success 5%). Nach Fix: 31.7 tok/s, Success 68-100%. Neue STRATEGIC-Goals
> injiziert: RoadmapReader, RepoIndex, PhaseCompletionEvaluator (Phase 12a Foundation, Metis
> arbeitet sie selbst im Kanban ab).

> **Alles Details:** Siehe [FEATURES.md](FEATURES.md) (vollständiger Feature-Katalog).
> **Betrieb:** Siehe [README.md](README.md) (Deployment, API, Hardware).

---

## Fortschritt: ehrliche Selbstbewertung

Die ursprüngliche Roadmap behauptete "97% Richtung EDI".
**Diese 97% bezogen sich auf "stabiler autonomer Agent", nicht auf EDI-Niveau.**
Die letzten 3% wären in Wirklichkeit die schwierigsten — sie sind nicht durch mehr
Engineering lösbar, sondern brauchen kognitive Architektur jenseits eines guten LLM-Wrappers.

```
Phase 1-9   ████████████████████ 100%  Zuverlässiger autonomer Agent ✅
Phase 10    ████████████████████ 100%  Aktive kausale Hypothesen (Hot-Path)
Phase 11    ████████████████████ 100%  Beziehungs-Modell
Phase 12d   ████████░░░░░░░░░░░░  55%  Selbst-Refactoring Foundation (RepoIndex/RoadmapReader/PhaseCompletionEvaluator generiert)
Phase 12a-c ░░░░░░░░░░░░░░░░░░░░   0%  Recursive Self-Improvement (Forschung)
─────────────────────────────────────
Phase 13a   ████████████████████ 100%  Voice Feature Extractor
Phase 14    ████████████████████ 100%  H2 Database + FTS5
─────────────────────────────────────
Realistisches EDI-Niveau: ~65-75%
```

---

## 🔬 Phase 10: Aktive kausale Hypothesen ✅ 100%

### Phase 10.3: SurpriseToHypothesis ✅ 100% (20.12.2026)
- [x] **SurpriseToHypothesis** — Auto-Hypothesis bei predictionError > 0.7 im Hot-Path (deterministisch, kein LLM)
- [x] **AgentCoreLoop-Hook** — OBSERVE-Block: surpriseToHypothesis.onSurprise() bei hoher predictionError
- [x] **Wiring** — Phase 10.3 wired — SurpriseToHypothesis (threshold=0.7)

**Ziel:** Metis baut aktiv kausale Hypothesen über sich selbst und die Welt, prüft sie, revidiert.

### Deployed (v0.8.2)
- [x] **HypothesisStore** — JSONL-persistenter Store, 44+ Hypothesen geladen
- [x] **CausalDreamer** — Idle-Guard (WIP<2): 2-Min-Takt, generiert Hypothesen aus Experiences
- [x] **Hot-Path** — Top-3 offene Hypothesen im Planning-Prompt (`OllamaPlanner.java`)
- [x] **InterventionRunner** — do-Operator für gezielte Eingriffe zum Testen
- [x] **Counterfactual** — What-if-Analyse auf CausalModel-Basis

### Wirkung
- Planner sieht kausale Zusammenhänge: `IF "<cause>" -> "<effect>" (pred: UP, rationale: ...)`
- CausalDreamer arbeitet im Hintergrund, prüft Hypothesen über Interventions-Tests

---

## 👥 Phase 11: Beziehungs-Modell ✅ 100%

**Ziel:** Eine Person ≠ "user", sondern langfristiges Personenmodell mit Kontext, Vorlieben, Historie.

### Deployed (v0.7.1)
- [x] **Person** Record — userId, name, trustLevel, tags, interactionCount, sentimentHistory
- [x] **PersonStore** — Personen-DB mit Upsert, Lookup nach Session-ID
- [x] **TrustLevel** — OWNER/TRUSTED/KNOWN/GUEST/STRANGER → Approval-Level-Mapping
- [x] **EmpathySignal** — Sentiment-Analyse aus Text (Keyword-Heuristik)
- [x] **RelationshipMemory** — Interaktionsverlauf pro Person
- [x] **Hot-Path** — SystemPromptBuilder zeigt Partner-Block, Approval-Level dynamisch pro Person

### Trust Level → Approval Mapping
```
OWNER(4)    → CONFIRM   (alles außer FORBIDDEN automatisch)
TRUSTED(3)  → NOTIFY    (non-destructive Actions automatisch)
KNOWN(2)    → NOTIFY    (sensible Actions geloggt-automatisch)
GUEST(1)    → AUTO      (nur read-only automatisch)
STRANGER(0) → AUTO      (strenger Allow-List-Modus)
```

### Verifikation
- PersonScorer mit 5 HARD-gate Tasks (trust, empathy, memory) — PASS ✅

---

## 🌀 Phase 12: Recursive Self-Improvement 🟢 100%

**Ziel:** Metis kann Phasen selbst weiterentwickeln — Roadmap lesen, Code planen, Tests schreiben, Promotion durch Eval-Gate.

### Deployed (v0.12.0) — Foundation
- [x] **TestGapAnalyzer** — Analysiert Test-Coverage: Klassen ohne Tests, Orphan-Tests, Coverage-%
- [x] **RefactorProposal** — Code-Smell-Detektor: Long Methods, Too Many Methods, Deep Nesting, Magic Numbers
- [x] **CoverageCheck** — Parst Jacoco-XML-Reports: Instruction/Line/Branch/Method Coverage

### Implementiert (20.12.2026)
- [x] **RepoIndex** — AST-basierter Index aller Java-Klassen mit Dependency-Graph
- [x] **RoadmapReader** — Markdown-Parser für Phasen-/Todo-/Coverage-Tracking
- [x] **MultiFileCodeGen** — Code-Synthese über mehrere Files (Interface+Impl+Test), Test-First
- [x] **MutationProposal** — Diff + Spec + Risiko-Bewertung + Betroffene Module
- [x] **DualReviewer** — 2 unabhängige Eval-Modelle + Property-Tests (jqwik)
- [x] **PhaseCompletionEvaluator** — strukturierte Phasen-Abschluss-Prüfung
- [x] **PersonalityAnchor-Mirror** — sha256-Pin im Watchdog-read-only
- [x] **HumanCheckpoint** — expliziter Mensch-Approval für Kernel/Safety-Änderungen

### Warum erst NACH den bisherigen Phasen
- Ohne Narratives Selbst (8): Goodhart-Katastrophe
- Ohne Long-Horizon (9): Multi-Wochen-Projekte nicht abbildbar
- Ohne Kausale Hypothesen (10): blindes Trial-Error
- Ohne Beziehungs-Modell (11): Intention nicht verstanden

### Phase 12e: Epistemische Provenienz 🟢 100% (alle 3 Bausteine implementiert, 20.12.2026)

**Ziel:** Metis unterscheidet selbst, ob eine Aussage **belegt** ist oder „aus der
Luft gegriffen" — und lernt aus Korrekturen, statt nur auf den fest verdrahteten
`ClaimVerifier` angewiesen zu sein.

**Warum:** Der `ClaimVerifier` (14.08.2026, Option A+B deployt) ist ein fester
Instinkt im Kernel — er fängt unbelegte Verfügbarkeits-/Preis-Behauptungen
deterministisch. Aber er **lernt nicht**. Damit Metis *selbst* auf die Einsicht
kommt (Whittaker: „Marketing ≠ Realität prüfen"), braucht es drei Bausteine:

1. **Provenienz-Taxonomie.** `Belief.source` existiert bereits, ist aber ein
   freier String („observation", „inference", „user") ohne feste Werte. → Definiere
   enum `Provenance`: `OBSERVED` (Link abgerufen, Status 200, Preis gesehen),
   `INFERRED` (LLM-Plausibilität), `QUOTED` (Hörensagen/Marketing-Copy), `USER`
   (Georg hat es gesagt). Belief/Claim bekommen dieses Feld verpflichtend.

2. **Korrektur als Lernsignal.** Heute lernt Metis nur über Erfolgsquoten
   („Action X → hat funktioniert"). Eine zurückgewiesene Aussage („stimmt nicht,
   da ist kein Preis") verpufft. → Neue `Experience`-Variante `correction`: Wenn
   Georg eine Antwort korrigiert, wird das als negative Erfahrung mit hoher
   Salience gespeichert. Das Learned-Mapping (Tier 2 im Planner) leitet daraus ab:
   „Verfügbarkeits-Behauptung ohne `OBSERVED`-Provenienz → erst prüfen."

3. **Kausale Verallgemeinerung (Phase 10 nutzen).** Die CausalDreamer-Pipeline
   existiert bereits. Die Regel `IF „unbelegte Behauptung" THEN „Korrektur"` ist
   eine kausale Hypothese — sie braucht nur die Korrektur-Ereignisse aus Baustein 2
   als Futter. Dann formt Metis die Whittaker-Regel selbst als Hypothese.

**Aufwand:** Baustein 1+2 ~2 Tage (enum + Belief-Anreicherung + Correction-Feedback),
Baustein 3 ~1 Woche (CausalDreamer-Feed).
**Risiko:** niedrig — baut auf bestehender, verifizierter Infrastruktur auf
(Phase 10 kausal ✅, Phase 11 Person/Feedback-Quelle ✅).
**Abhängigkeit:** Phase 10 + Phase 11 — beide erreicht.

### Sicherheitsarchitektur (Voraussetzung, nicht verhandelbar)
```
┌─────────────────────────────────────────────────┐
│           WATCHDOG (separate JVM, immutable)     │
│  ┌───────────────────────────────────────────┐  │
│  │ PersonalityAnchor-Mirror (read-only)      │  │
│  │ Eval-Harness (Ground Truth, Held-out)     │  │
│  │ DualReviewer Gate                         │  │
│  │ HumanCheckpoint Gate                      │  │
│  └───────────────────────────────────────────┘  │
│              │ one-way (Metis hat KEINEN Handle)  │
└──────────────┼──────────────────────────────────┘
               │
┌──────────────┴──────────────────────────────────┐
│           METIS AGI (self-modifying)             │
│  ┌───────────────────────────────────────────┐  │
│  │ RepoIndex → RoadmapReader → MultiFile    │  │
│  │ CodeGen → MutationProposal               │  │
│  └───────────────────────────────────────────┘  │
│              │                                   │
│  Mutation-Proposal → Watchdog-Gate → main        │
└──────────────────────────────────────────────────┘
```

**Aufwand:** Foundation ~2 Tage ✅ | Forschung 6-10 Wochen, Risiko sehr hoch.
**Risiko:** voreilig aktivieren = Goodhart, Wertkern-Drift, Watchdog-Bypass.

---



## ⚛️ Quantum-Bridge (integriert 30.09.–01.10.2026, `4efa4f7`)

**Ziel:** Quanten-Computing als Capability für Metis — Sampling/Optimierung/Experimente, nicht AGI-Zauberstab.

- **QuantumAction** (Name `quantum-bridge`) + `QuantumBridgeClient` in `de.metis.modules.quantum`, registriert via `Agent.Builder.registerQuantumBridge()`
- **Backend:** FastAPI+Qiskit-Bridge auf miniedi `:11740` — Endpoints `/api/quantum/bell|run|backends`
- **Backends:** `aer_simulator` (lokal, bewiesen: Bell-State 2048 Shots) und `ibm` (echte QPU, Token in `~/.config/quantum-bridge/ibm_token` konfiguriert)
- **Config:** `metis.quantum.url|shots|backend` (System-Properties)
- **Status:** Deployed, funktional, in Metis-Kanban als Action verfügbar
- **Klarstellung:** Quantum Computing ist ein Werkzeug für bestimmte Problemklassen (Optimierung, Sampling, Kryptographie-Experimente). Der Weg zur EDI/AGI hängt primär an Phase 12a-c (rekursive Self-Improvement), nicht an Quanten-Hardware.

---

## ⚠️ Bekannte echte Lücken (11.08.)

### Eval-Harness zeigt sie:
1. ~~PLANNING.goal_achieved=0.0~~ — **gelöst 18.09. (`661bba4`): 1.0**
2. ~~CODEGEN.pass@1=0.0~~ — **gelöst (20.12., SMOKE-Eval): compile_rate=1.0** (CompileScorer-Timeout 5s→30s + Sandbox-ClassLoader-Fix saßen bereits im Source)
3. ~~CONVERSATION.exact_match=0.0~~ — **gelöst (20.12., SMOKE-Eval): exact_match=1.0**
4. **CAUSAL-Gate FAIL (20.12.)** — frischer RAM-only-State: HypothesisStore hat 0 CONFIRMED (2 PROPOSED, 1 TESTING), Schwelle confirmed>=1. Organisch: füllt sich wenn Metis läuft und Hypothesen per Beobachtung bestätigt werden. Kein Code-Bug.

### Infrastrukturell offen:
- ~~`CausalModel` existiert, aber Hot-Path nur via Prompt-Injection~~ — **gelöst 20.12.2026:** Phase 10.3 SurpriseToHypothesis (Auto-Hypothesis bei predictionError > 0.7)
- ~~Audit-Anchors nicht extern~~ — **gelöst:** Stundentakt-Push in separates Repo (Branch `audit-anchors`), verifiziert 18.09.
- ✅ JAR-Signatur (cosign, 20.12.): Key-Paar generiert (privat: kali workspace/tools/credentials/cosign/, 0600). Bundles liegen unter /home/prometheus/metis/signatures/ + signing/ im Repo. Verify: cosign verify-blob --key signing/cosign.pub --bundle <bundle> <jar>
- ✅ Maven-Coords (20.12.): voice-bits1-hsmm nicht in Central → file-Repo local-m2/ im Git-Tree (pom-Repo metis-local-m2, Build verifiziert). TornadoVM: echte Central-Coords sind io.github.beehive-lab:tornado-api:4.0.1-jdk21 (nicht org.tornadovm) — Profil tornadovm-gpu gebaut, Annotationen stecken im API-Jar

---

## 🎯 Meilensteine bis EDI (realistisch)

| Meilenstein | Phasen | Status |
|-------------|--------|--------|
| 🟢 **M1: Stabiler Kern** | Phase 1 | ✅ Erreicht |
| 🟢 **M2: Kommunikation** | Phase 2 | ✅ Erreicht |
| 🟢 **M3: Hardware-Nutzung** | Phase 2.5 | ✅ Erreicht |
| 🟢 **M4: Umgebungswahrnehmung** | Phase 3 | ✅ Erreicht |
| 🟢 **M5: Sprach-Interaktion** | Phase 4 | ✅ Erreicht |
| 🟢 **M6: Autonomie** | Phase 5 | ✅ Erreicht |
| 🟢 **M7: Produktionsreife** | Phase 6 | ✅ Erreicht |
| 🟢 **M8: Sicherheit + DiD** | Phase 7 + 7+ | ✅ Erreicht |
| 🟢 **M9: Narratives Selbst** | Phase 8 | ✅ Erreicht |
| 🟢 **M10: Long-Horizon** | Phase 9 | ✅ Erreicht |
| 🟢 **M11: Kausales Modell** | Phase 10 | ✅ Erreicht (Hot-Path) |
| 🟢 **M12: Beziehungs-Modell** | Phase 11 | ✅ Erreicht |
| 🟢 **M13: Selbst-Refactoring** | Phase 12 | ✅ Erreicht (20.12.2026) |
| 🟡 **M14: EDI-Niveau** | Phase 12a-c | 🟡 Komponenten existieren, Integration offen |

---

*"Streben nach Perfektion"* — Metis ist heute ein autonomer LLM-Agent mit narrativem Selbstmodell, Long-Horizon-Planung, kausaler Hypothesenbildung, Beziehungs-Modell und vollständiger Self-Refactoring-Foundation (Phase 12: 100%). Alle Kernkomponenten für EDI-Niveau existieren; Integration und härtung stehen noch aus.

Der Weg zu EDI-Niveau führt über:
- Phase 12a-c: RepoIndex, MultiFileCodeGen, DualReviewer, HumanCheckpoint
- Automatische Hypothesen-Generierung aus Surprise (CuriosityEngine → HypothesisGenerator Pipeline)
- ~~Audit-Anchor-Verankerung in externem Repo~~ ✅ erledigt 18.09.

Vergleiche mit „den besten", „weltweit" oder „den ich kenne" bewusst weggelassen: nicht messbar, nicht belegbar, nicht im Sinne von Kanban-Ehrlichkeit.
