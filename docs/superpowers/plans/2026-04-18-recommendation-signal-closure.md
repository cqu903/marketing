# Recommendation Signal Closure Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make recommendation generation satisfy the V1 roadmap by consuming persisted decision signals, applying explicit guardrails, and producing stable recommendation IDs.

**Architecture:** Keep the existing Spring Boot service/job shape, but shift `RecommendationService` from trend-only reads to decision-signal-backed recommendation candidates. Reuse persisted `MarketSignal` rows as the source of truth, derive deterministic recommendation identity from stable business keys, and keep `GenerateRecommendationsJob` duplicate-safe when rerun for the same snapshot.

**Tech Stack:** Java 21, Spring Boot 3, Spring Data JPA, Jackson, JUnit 5, Mockito, Maven

---

### Task 1: Lock the expected recommendation behavior with tests

**Files:**
- Modify: `src/test/java/com/company/acquisition/service/RecommendationServiceTest.java`
- Modify: `src/test/java/com/company/acquisition/jobs/GenerateRecommendationsJobTest.java`

- [ ] Add a failing service test that proves recommendations are generated from persisted `decision_support_signal` rows rather than trend-only rows.
- [ ] Add a failing service test that proves the recommendation external ID is deterministic for the same signal snapshot/channel/keyword/action tuple.
- [ ] Add a failing job test that proves rerunning recommendation generation for the same inputs does not create duplicate persisted recommendations.

### Task 2: Implement signal-driven recommendation generation

**Files:**
- Modify: `src/main/java/com/company/acquisition/service/RecommendationService.java`
- Modify: `src/main/java/com/company/acquisition/service/ScoringService.java`

- [ ] Read the persisted signal set by snapshot/date and join `decision_support_signal`, `funnel_quality_signal`, `auction_signal`, and `channel_comparison_signal` data needed for recommendation decisions.
- [ ] Replace placeholder scoring inputs with signal-backed values and explicit guardrail reasons aligned to the roadmap constraints.
- [ ] Generate deterministic recommendation IDs from stable business keys instead of random UUIDs.

### Task 3: Make recommendation persistence idempotent for a snapshot

**Files:**
- Modify: `src/main/java/com/company/acquisition/jobs/GenerateRecommendationsJob.java`
- Modify: `src/main/java/com/company/acquisition/repository/RecommendationRepository.java` (if query support is needed)

- [ ] Before persisting, detect existing recommendations for the same external IDs and avoid inserting duplicates.
- [ ] Preserve the existing API/read-model behavior while making the scheduled job safe to rerun.

### Task 4: Verify against the roadmap acceptance slice

**Files:**
- Modify: `README.md` only if runtime behavior changes need operator notes

- [ ] Run focused tests for recommendation service/job behavior.
- [ ] Run `mvn test`.
- [ ] Run `mvn -q -DskipTests package`.
- [ ] Confirm the implementation advances these roadmap checkpoints: repository-driven recommendations, explicit guardrails, explainable channel-specific decisions, and recommendation ID consistency.
