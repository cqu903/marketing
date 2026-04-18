# Acquisition Decision V1 Delivery Roadmap Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the current runnable prototype into a V1 acquisition decision assistant that satisfies the design doc's core in-scope requirements.

**Architecture:** Keep the existing Spring Boot + MySQL + Flyway skeleton, but replace hard-coded demo logic with a real pipeline: channel ingestion -> funnel event ingestion -> attribution bridge -> signal computation -> constrained recommendation generation -> human review + feedback capture. Deliver this in vertical slices so every milestone leaves the system runnable and testable.

**Tech Stack:** Java 21, Spring Boot 3, Spring Data JPA, Flyway, MySQL 8, Spring Scheduler, Jackson, JUnit 5, Mockito, Maven

---

## Priority Order

1. Real data foundation first: ingest internal funnel events and persist attribution links
2. Replace hard-coded jobs with repository-backed computations
3. Add governance constraints and channel-specific decision logic
4. Add anomaly alerts and operational verification
5. Only then call the system V1-complete

## Delivery Phases

### Phase 1: Fill the missing persistence and domain gaps
- Add the missing repositories promised by the plan: `AttributionBridgeRepository`, `FunnelEventRepository`, `KeywordMasterRepository`
- Add tests proving these repositories and entities support the required lookup paths
- Verify migrations and entity mappings still pass with `mvn test`

### Phase 2: Build real internal funnel ingestion
- Add a dedicated funnel ingestion service for registration, application, approval, and funding events
- Persist `FunnelEvent` rows instead of keeping funnel data only in the design doc
- Add a scheduled job or bootstrap ingestion path for internal business events
- Verify the system can answer: "which user/application/loan events happened and when?"

### Phase 3: Turn attribution from helper method into a persisted workflow
- Link touchpoints to funnel events using click id, user id, application id, and loan id where available
- Persist `AttributionBridge` records with both platform attribution and internal attribution views
- Add tests for late-stage events where only `loan_id` remains available
- Verify funding outcomes can be tied back to channel/campaign/ad group/keyword

### Phase 4: Replace static signal generation with repository-backed signal computation
- Read ingested touchpoints, keyword master data, and attribution/funnel outcomes to compute real signals
- Build keyword trend, competitor, cost pressure, and funnel quality signals from stored data
- Stop hard-coding `loan app` and `competitor_x` in jobs
- Verify signal output changes when input data changes

### Phase 5: Upgrade scoring into explicit business-governed decisioning
- Extend scoring to handle daily budget cap, monthly budget cap, CPA ceiling, and keyword-class rules
- Introduce explicit keyword class handling for brand, defense, competitor, and generic terms
- Keep constraints as guardrails rather than hiding them inside one blended score
- Verify ineligible recommendations are blocked for each guardrail independently

### Phase 6: Split decision logic by channel family
- Add separate decision paths for Web (`google`, `meta`) and App (`apple_search_ads`, `google_play`)
- Reuse shared intelligence, but let bid/action logic differ by channel family
- Keep recommendations explainable with evidence and risk notes
- Verify the same keyword can produce different actions across Web and App when inputs differ

### Phase 7: Make recommendation generation data-driven end to end
- Replace the fixed sample recommendation in `GenerateRecommendationsJob`
- Generate recommendation candidates from stored signals + scoring + constraints
- Persist recommendation evidence, reason codes, and recommendation IDs consistently
- Verify `/recommendations` reflects actual pipeline output rather than seeded demo data

### Phase 8: Add V1 anomaly alerting
- Implement hourly anomaly detection for major regressions such as CPA spikes, conversion drops, or missing ingestion
- Persist or expose anomalies through a dedicated API or alert table
- Add tests for anomaly thresholds and suppression behavior
- Verify the system covers the design doc's "daily recommendation package and hourly anomaly alerts"

### Phase 9: Operational hardening and acceptance
- Run full local workflow: migration, boot, scheduled generation, API smoke checks
- Add README sections for sample seed/fixture flow so another engineer can validate locally
- Remove remaining prototype assumptions from code comments and job defaults
- Verify every in-scope requirement in the design doc maps to concrete code and tests

## Concrete Backlog, Ordered

### P0 - Must finish before calling this V1
- Implement `FunnelEventRepository`, `AttributionBridgeRepository`, `KeywordMasterRepository`
- Add internal funnel ingestion flow
- Persist attribution bridge records from real ingested data
- Replace hard-coded signal job payloads with computed signals
- Replace hard-coded recommendation generation with repository-driven recommendations
- Add budget and keyword-class constraints
- Add channel-specific decision logic
- Add hourly anomaly alerting

### P1 - Needed for a believable pilot
- Add fixture/seeding support for local validation without external APIs
- Add endpoint or report view for anomaly state
- Add more query methods for recommendation review workflows
- Add integration tests that cover multi-step data flow from touchpoint -> attribution -> signal -> recommendation

### P2 - Nice to have after V1 acceptance
- Real external API clients instead of current empty connector stubs
- Better observability and job run history
- Dashboard/reporting layer for analysts
- More advanced predictive scoring or incremental experimentation hooks

## Suggested File-Level Work

### New files likely needed
- `src/main/java/com/company/acquisition/repository/AttributionBridgeRepository.java`
- `src/main/java/com/company/acquisition/repository/FunnelEventRepository.java`
- `src/main/java/com/company/acquisition/repository/KeywordMasterRepository.java`
- `src/main/java/com/company/acquisition/service/FunnelEventIngestionService.java`
- `src/main/java/com/company/acquisition/jobs/IngestFunnelEventsJob.java`
- `src/main/java/com/company/acquisition/service/AnomalyDetectionService.java`
- `src/main/java/com/company/acquisition/jobs/DetectAnomaliesJob.java`
- `src/test/java/com/company/acquisition/service/FunnelEventIngestionServiceTest.java`
- `src/test/java/com/company/acquisition/service/AnomalyDetectionServiceTest.java`
- `src/test/java/com/company/acquisition/jobs/DetectAnomaliesJobTest.java`

### Existing files that need substantive modification
- `src/main/java/com/company/acquisition/service/IngestionService.java`
- `src/main/java/com/company/acquisition/service/AttributionService.java`
- `src/main/java/com/company/acquisition/service/SignalService.java`
- `src/main/java/com/company/acquisition/service/ScoringService.java`
- `src/main/java/com/company/acquisition/service/RecommendationService.java`
- `src/main/java/com/company/acquisition/jobs/BuildSignalsJob.java`
- `src/main/java/com/company/acquisition/jobs/GenerateRecommendationsJob.java`
- `src/main/java/com/company/acquisition/api/RecommendationController.java`
- `src/main/resources/db/migration/V1__init_schema.sql`
- `README.md`

## Acceptance Checklist
- Cross-channel ingestion is no longer stub-only for the chosen V1 data path
- Internal funnel data for registration/application/approval/funding is stored and queryable
- Attribution bridge records are persisted with dual-truth fields
- Signal generation depends on stored input data, not constants
- Recommendation generation depends on real signal + scoring output, not constants
- CPA, daily budget, monthly budget, and keyword-class rules are enforced explicitly
- Web and App channels do not share one identical decision formula
- Hourly anomaly alerts exist and are test-covered
- Recommendation review and feedback APIs still work after the pipeline upgrade
- `mvn test` and package build remain green
