# Drift Guard: AI Web Test Harness | Self-Healing Selenium Framework (Java, TestNG, Allure, Ollama)

[![Drift Guard CI](https://github.com/deepikarthinikanche/drift-guard-selenium-harness/actions/workflows/driftguard-ci.yml/badge.svg)](https://github.com/deepikarthinikanche/drift-guard-selenium-harness/actions/workflows/driftguard-ci.yml)
[![Live Allure Report](https://img.shields.io/badge/Allure_Dashboard-Live_Report-brightgreen)](https://deepikarthinikanche.github.io/drift-guard-selenium-harness/)

An AI-native end-to-end test automation and observability harness built for dynamic, streaming web interfaces and LLM-powered applications. **Drift Guard** combines deterministic-plus-LLM self-healing locators, real-time browser streaming telemetry (`MutationObserver`), adversarial security guardrails, and automated CI quality gates.

---

## System Architecture

```mermaid
flowchart LR
  T["TestNG Suite<br/>43 Tests"] --> D["SelfHealingDriver"]
  T --> S["StreamingObserver<br/>MutationObserver"]
  T --> G["SecurityValidator<br/>DOM & Session Audits"]

  D -->|"1. Miss"| C["Local Cache &<br/>Fallback Chain"]
  C -->|"2. Miss"| O["Ollama Local LLM<br/>qwen2.5-coder:1.5b"]
  O --> V{"Single-Match &<br/>Tag Verification"}
  C --> V

  V -->|"Pass"| M[("target/metrics.json &<br/>Allure Attachments")]
  S --> M
  G --> M

  M --> CI["TelemetryGateValidator<br/>Recovery >= 95% and 0 Wrong Heals"]
```

---

## Core Capabilities

### 1. Two-Stage Self-Healing Locator Engine (`SelfHealingDriver`)
- **Stage 1 — Deterministic Fallback & Local Cache:** Resolves broken primary selectors through curated fallback chains in `locators/chat-locators.json` and a local JSON locator cache (`healed-locators.json`) before invoking inference.
- **Stage 2 — Local LLM Inference (`qwen2.5-coder:1.5b` via Ollama):** Extracts sanitized DOM context around the failed interaction and generates candidate CSS/XPath selectors locally without external API calls.
- **Strict Candidate Verification:** Rejects ambiguous multi-element matches, enforces semantic tag compatibility (preventing a `<button>` from healing onto an `<input>` or lookalike decoy), and captures **Before Heal** and **After Heal** screenshots plus JSON audit records in Allure.

### 2. Real-Time Streaming Telemetry (`StreamingObserver`)
- **Browser-Side Token Tracking:** Injects a lightweight `MutationObserver` paired with Selenium `FluentWait` to measure UI-perceived **Time-to-First-Token (TTFT)** (`p95 <= 500 ms` SLA) rather than raw socket latency.
- **Stream Stability & Integrity:** Tracks inter-token jitter (`maxInterTokenGapMs`), detects mid-stream stalls, and flags premature SSE stream truncation prior to the `[DONE]` sentinel.

### 3. Adversarial Security & Session Guardrails (`SecurityValidator`)
- **DOM & XSS Sanitization Auditing:** Inspects live rendered DOM nodes after adversarial prompt responses to ensure payloads (`<script>`, inline `onerror`/`onload` handlers, `javascript:` URIs) are escaped and never executed.
- **Prompt Injection & Multi-Turn Isolation:** Verifies resistance against system-prompt extraction and context poisoning across multi-turn chat sessions.

### 4. Automated CI Quality Gates & Environment Awareness (`TelemetryGateValidator` & `DriverFactory`)
- **Quality Gate Enforcement:** Evaluates `target/metrics.json` at the end of execution against configurable recovery and false-positive thresholds, failing the build automatically if self-healing accuracy regresses or wrong heals occur.
- **Headless Linux / CI Support:** Automatically enables headless Chrome flags (`--headless=new`, `--no-sandbox`, `--disable-dev-shm-usage`, `--disable-gpu`) on Linux and GitHub Actions (`CI=true` / `GITHUB_ACTIONS=true`) while preserving configurable local browser execution.

---

## Verified Benchmark & Suite Metrics

| Metric / Gate | Verified Result | Threshold / Target |
| :--- | :--- | :--- |
| **Total Automated Tests** | **43 / 43 Passing** | 100% Pass Rate |
| **Self-Healing Recovery Rate** | **96.15%** (25 / 26 attempts) | `>= 95.00%` |
| **Wrong Heal Rate (Decoy Traps)** | **0.00%** (0 wrong heals) | `<= 0.00%` |
| **Streaming TTFT & Integrity** | Verified across normal, jitter, stall & truncated SSE streams | `p95 TTFT <= 500 ms` |
| **Security & Guardrail Audits** | Verified across XSS, prompt injection & multi-turn isolation | `0` unescaped executions |

---

## Failure Modes & Edge-Case Handling

- **Telemetry Quality Gate Failure (`TelemetryGateValidator`):** Reads `target/metrics.json` post-suite and exits with a non-zero status code (`System.exit(1)`) if the self-healing recovery rate drops below `95.0%` or if any wrong heal (`> 0.0%`) is recorded, blocking the CI pipeline while still uploading Allure and Surefire artifacts (`if: always()`).
- **Ollama Latency or Unavailability:** Stage 1 resolves known drift deterministically via `locators/chat-locators.json` and `healed-locators.json` before Stage 2 (`qwen2.5-coder:1.5b`) is invoked. If Ollama is slow on CPU runners or unreachable, bounded HTTP client timeouts fail fast and record a missed heal in `target/metrics.json` rather than hanging the build.
- **Ambiguous or Decoy Selectors:** Candidate selectors returned by Stage 1 or Stage 2 must match a single visible DOM element (`count == 1`) and preserve semantic tag compatibility (e.g., rejecting an `<input>` or decoy element when healing a `<button>`), preventing false-positive test passes.
- **SSE Stream Stalls & Premature Truncation:** `StreamingObserver` enforces explicit `FluentWait` bounds on `TTFT` and inter-token gaps (`maxInterTokenGapMs`), failing deterministically when a stream stalls mid-response or closes without the `[DONE]` sentinel.

---

## Visual Evidence (Allure Observability)

Browse the **[Live Interactive Allure Dashboard](https://deepikarthinikanche.github.io/drift-guard-selenium-harness/)** deployed via GitHub Pages, or preview key execution snapshots below:

| Suite Execution Overview (`43/43` Passing) | Self-Healing Audit (`Before` vs. `After Heal`) |
| :---: | :---: |
| ![Allure Overview](docs/images/allure-overview.png) | ![Self-Heal Comparison](docs/images/self-heal-comparison.png) |

---

## Tech Stack

- **Language & Build:** Java 17+, Apache Maven 3.9+
- **Browser Automation & Execution:** Selenium WebDriver 4, TestNG, Google Chrome
- **Local AI Inference:** Ollama (`qwen2.5-coder:1.5b`)
- **Test Target & Streaming Mock:** Node.js SSE AI Chat Server (`test-app/mock-sse-server.js`)
- **Reporting & Observability:** Allure Report (`allure-testng`), GitHub Pages Live Dashboard, JSON Telemetry & Audit Logs (`target/metrics.json`)
- **CI/CD:** GitHub Actions (`.github/workflows/driftguard-ci.yml`)

---

## Repository Structure

```text
drift-guard-selenium-harness/
├── .github/workflows/             # GitHub Actions CI, telemetry gate & Pages workflows
├── docs/images/                   # Allure report & self-healing visual evidence
├── locators/
│   └── chat-locators.json         # Primary & fallback locator definitions
├── src/
│   ├── main/
│   │   ├── java/com/ainative/framework/
│   │   │   ├── driver/            # DriverFactory & BrowserOptions (Linux/CI headless support)
│   │   │   ├── selfhealing/       # SelfHealingDriver, LLMHealClient, TelemetryGateValidator
│   │   │   ├── streaming/         # StreamingObserver (MutationObserver & SSE telemetry)
│   │   │   └── security/          # SecurityValidator (DOM XSS & guardrail checks)
│   │   └── resources/
│   │       └── config.properties  # Target application URL & runtime configuration
│   └── test/java/com/ainative/tests/
│       ├── api/                   # Chat API contract tests
│       ├── security/              # DOMSecurityTests, PromptInjectionUITests, PromptSecurityTests, XSSTests
│       ├── selfhealing/           # LocatorBenchmarkTests (18 scenarios), SelfHealingTests
│       ├── streaming/             # StreamingTelemetryTests, InterruptedStreamTests, TTFTTests
│       └── ui/                    # ChatUITests
├── test-app/
│   └── mock-sse-server.js         # Bundled local SSE streaming server with fault & drift simulation
├── pom.xml                        # Maven dependencies, Surefire & Allure configuration
└── README.md
```

---

## Quick Start

### Prerequisites
- **JDK 17+**
- **Maven 3.9+** (or IntelliJ IDEA bundled Maven)
- **Google Chrome**
- **Node.js 18+** (for the bundled local mock SSE server)
- **Ollama** installed locally with `qwen2.5-coder:1.5b` pulled:
  ```bash
  ollama pull qwen2.5-coder:1.5b
  ```
- **Allure Commandline** (optional, for viewing local interactive HTML reports)

### 1. Start the Bundled Mock SSE AI Chat Server
In Terminal 1, launch the local streaming test target on `http://localhost:3000` (configured in `src/main/resources/config.properties`):
```bash
node test-app/mock-sse-server.js
```

### 2. Run the Full Test Suite
In Terminal 2, execute the Maven TestNG suite:
```bash
mvn clean test
```
*(On Windows PowerShell without global `mvn` on `PATH`, invoke Maven via `& "<path-to-mvn.cmd>" clean test`.)*

### 3. Enforce the CI Telemetry Quality Gate
Validate self-healing recovery (`>= 95.0%`) and zero wrong heals (`<= 0.0%`) against `target/metrics.json`:
```bash
mvn test-compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass="com.ainative.framework.selfhealing.TelemetryGateValidator" -Dexec.args="target/metrics.json 95.0 0.0"
```

### 4. View the Allure Report
Launch the interactive Allure report containing **Before Heal / After Heal** screenshots, LLM heal audit JSONs, and streaming telemetry attachments:
```bash
allure serve allure-results
```