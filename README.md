# Drift Guard: AI Web Test Harness | Self-Healing Selenium Framework (Java, TestNG, Allure, Ollama)

[![Drift Guard CI](https://github.com/deepikarthinikanche/drift-guard-selenium-harness/actions/workflows/driftguard-ci.yml/badge.svg)](https://github.com/deepikarthinikanche/drift-guard-selenium-harness/actions/workflows/driftguard-ci.yml)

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