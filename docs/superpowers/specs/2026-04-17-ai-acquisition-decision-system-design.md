# AI Acquisition Decision System Design

Date: 2026-04-17

## 1. Goal

Build an AI-assisted acquisition decision system for cross-channel performance marketing. The system should help the team respond quickly to external market changes, discover valuable keywords, recommend bidding strategies, and improve customer acquisition quality across Web and App channels.

The first business priority is growth: maximize new customer acquisition while respecting business constraints such as CPA, daily budget, and monthly budget.

## 2. Business Context

The system needs to support these channel groups:

- Web acquisition: Google and Meta
- App acquisition: Apple Search Ads and Google Play related acquisition/search traffic
- Future expansion: third-party aggregators such as MoneyHero

The system must optimize not only front-end volume, but also back-end quality. Internal business funnel truth is based on:

- Registration
- Application
- Approval pass rate
- Funding / disbursement

The system should evaluate traffic quality through the full funnel rather than relying only on platform-side conversions.

## 3. Core Principles

### 3.1 Layered truth

Use two parallel truths:

- Platform truth: used for in-platform optimization signals and short-term tuning
- Business truth: used for actual business value, quality evaluation, and budget decisions

These two truths may conflict. Conflict is expected and must be handled explicitly rather than forced into one number.

### 3.2 Broad collection, narrow decisioning

- Data collection layer should be broad and preserve useful external signals
- Decision layer should stay narrow in V1 and only use stable, high-value, explainable signals
- New signals should first enter as observation features before being promoted into production decision logic

### 3.3 Human-in-the-loop

V1 is an AI decision assistant, not a fully automated bidder.

- AI produces recommendations
- Human reviews and executes
- The system records execution and outcome for learning

### 3.4 Stage-based optimization

The system should not optimize a single shallow metric. It should optimize in stages:

- Short-cycle proxy signals: registration and application
- Medium-cycle quality signal: approval pass rate
- Longer-cycle value signal: funding / disbursement

### 3.5 Constraints are hard guards

These constraints must remain explicit and should not be hidden inside a single weighted score:

- CPA ceiling, currently targeted within 4000
- Daily budget cap
- Monthly budget cap
- Special handling for brand, defense, and competitor keywords

## 4. Scope

### 4.1 V1 in scope

- Cross-channel data ingestion for Google, Meta, Apple Search Ads, and Google Play core data
- Internal funnel data ingestion for registration, application, approval, and funding
- Dual-attribution bridge connecting external touchpoints to internal outcomes
- Keyword asset library with grouping and intent classification
- Monitoring for keyword trend, bidding environment, and competitor changes
- Rule-based plus score-based recommendation engine
- Daily recommendation package and hourly anomaly alerts
- Human review workflow and recommendation feedback capture

### 4.2 V1 out of scope

- Fully automated execution
- One black-box model for all channels
- Heavy unified data-platform transformation
- Deep creative-generation workflow
- Deep integration of third-party aggregators into the main decision loop
- Full incremental attribution experimentation system

### 4.3 Future scope

- Incrementality experimentation for brand, competitor, and high-spend keyword groups
- Third-party aggregator intelligence
- Stronger predictive modeling
- Creative recommendation expansion
- Cross-channel budget allocation optimization

## 5. System Architecture

### 5.1 Data ingestion layer

Purpose:

- Collect raw external and internal data
- Preserve data fidelity
- Enable future expansion without redesigning the input layer

Inputs include:

- Platform data from Google, Meta, Apple Search Ads, Google Play
- Search trend and auction-related signals
- Competitor monitoring signals
- Internal business events from registration through funding

### 5.2 Attribution and identity bridge layer

Purpose:

- Bind ad touchpoints to internal user, application, and funding outcomes
- Maintain both platform attribution and internal business attribution

This layer is the foundation for tying funding outcomes back to:

- Channel
- Campaign
- Ad group
- Keyword

### 5.3 Unified intelligence layer

Purpose:

- Convert raw data into interpretable opportunity and risk signals

Examples:

- A keyword cluster is rising in demand
- A competitor has changed direction on a high-intent area
- A keyword performs well on registration but weakly on funding
- A keyword has room on one channel but is overheated on another

### 5.4 Feature and scoring layer

Purpose:

- Turn intelligence signals into decision-ready scores

Main score groups:

- Funnel quality scores: registration, application, approval, funding
- Competitive opportunity score: trend, cost pressure, competitive intensity, whitespace
- Channel fit score: whether the keyword fits Web, App, or both

### 5.5 Channel-specific decision layer

Purpose:

- Apply shared intelligence with channel-specific logic

Two primary decision lines in V1:

- Web decision line: Google and Meta
- App decision line: Apple Search Ads and Google Play

Shared intelligence should not imply one identical bidding formula for every channel.

### 5.6 Constraint and governance layer

Purpose:

- Enforce business rules and safety boundaries

Examples:

- CPA must stay within acceptable range
- Budget limits must be respected
- Hourly engine can suggest, but not auto-execute
- Keyword classes can have different treatment rules

### 5.7 Recommendation output layer

Purpose:

- Deliver explainable, reviewable, actionable recommendations

Output format:

- Today’s priority actions
- Keyword opportunity list
- Bid range recommendations
- Why this is recommended
- Risk notes and “do not act” suggestions

### 5.8 Feedback learning layer

Purpose:

- Capture whether recommendations were accepted
- Measure post-execution outcomes
- Improve rules, weights, and later models

## 6. Core Data Model

### 6.1 Acquisition touchpoint

Captures a marketing touchpoint or attributable source.

Minimum fields:

- channel
- campaign_id
- ad_group_id
- keyword_id
- keyword_text_snapshot
- creative_id if available
- click_id / attribution token / referrer
- touch_time
- device / platform / geography context

### 6.2 Business identity objects

Internal identity chain should include:

- visitor_id or device_id
- user_id
- application_id
- loan_id

These identities should not be collapsed into a single object too early.

### 6.3 Attribution bridge

Connects touchpoint data to internal business entities and preserves both attribution views:

- platform_attribution_*
- internal_attribution_*

This prevents one attribution system from overwriting the other.

### 6.4 Funnel events

A unified event stream for:

- Registration
- Application submitted
- Approval passed or rejected
- Funding / disbursement

Each event should include event type, event time, business IDs, and important business attributes.

### 6.5 External market signal objects

Separate signal families:

- keyword_trend_signal
- auction_signal
- competitor_signal
- later: aggregator_signal

### 6.6 Keyword master

The internal keyword asset library should include:

- normalized_keyword
- raw_keyword_text
- intent_type
- theme / cluster
- channel_applicability
- status such as watchlist, priority, experimental, or negative candidate

### 6.7 Recommendation object

Every recommendation should preserve:

- recommendation_id
- date
- channel
- scope
- action_type
- recommended_range
- reason_codes
- evidence_snapshot
- confidence

### 6.8 Execution feedback object

Tracks:

- acceptance or rejection
- executor
- execution time
- actual change made
- post-effect observation window

## 7. Decision Engine

The decision engine should use layered judgment rather than a single black-box score.

### 7.1 Opportunity identification

Candidate keywords and themes come from:

- rising search trends
- competitor changes
- historically strong but declining share assets
- new long-tail opportunities
- App Store / Play Store emerging opportunities

### 7.2 Opportunity classification

Classify opportunities into groups such as:

- brand defense
- high-intent generic
- competitor
- exploratory long-tail
- trend / event-driven

These groups should use different strategies.

### 7.3 Channel fit evaluation

Determine whether an opportunity is best suited for:

- Web
- App
- both

and at what confidence level.

### 7.4 Quality scoring

Use stage-based scoring rather than a single shallow score:

- registration potential
- application potential
- approval quality
- funding value

V1 can start with business-adjustable weights, with later calibration based on historical outcomes.

### 7.5 Competition and cost scoring

Estimate whether the opportunity is still worth competing for now:

- cost inflation
- auction pressure
- share opportunity
- demand trajectory
- historical cost control behavior

### 7.6 Constraint check

Before any recommendation is emitted, evaluate:

- CPA feasibility
- daily budget room
- monthly budget room
- keyword-class rules

### 7.7 Action generation

Possible actions include:

- raise bid
- lower bid
- watch only
- expand keywords
- create new keyword group
- add negatives
- shift budget
- request creative support

### 7.8 Recommendation explanation

Every recommendation should include:

- trigger reason
- evidence
- risk notes

## 8. Operating Cadence

### 8.1 Hourly engine

- Monitor anomalies and fast-changing signals
- Detect emerging hot keywords, abnormal cost shifts, competitor moves, or share drops
- Output alerts or light recommendations
- No major structural changes by default

### 8.2 Daily engine

- Main decision cadence
- Refresh keyword priorities
- Refresh bid range recommendations
- Refresh budget direction suggestions
- Produce the primary mixed-format recommendation package

### 8.3 Weekly engine

- Strategic review and structure adjustment
- Identify themes to expand or retire
- Reassess channel priorities
- Review recommendation quality and weight setting

## 9. Dual Attribution Handling

Conflicts between platform attribution and internal attribution are expected.

Conflict policy:

- Platform attribution is primarily for platform-facing optimization
- Internal attribution is primarily for business and budget decisions
- AI recommendation logic uses both, with greater weight on business truth for longer-horizon decisions

Recommended interpretation labels:

- Platform strong / Business strong
- Platform strong / Business weak
- Platform weak / Business strong
- Platform weak / Business weak

These labels should appear in analysis and recommendation outputs where relevant.

## 10. Incrementality Roadmap

Incrementality is not in V1 delivery scope, but it must be part of long-term planning and architecture readiness.

Future priority areas for incrementality validation:

- brand keywords
- competitor keywords
- high-spend keyword clusters
- assets with strong front-end metrics but weak downstream quality
- assets with heavy cross-channel credit overlap

V1 should leave room for future experimentation by preserving:

- experiment labels
- region and time-slice comparability
- keyword-group level tracking

## 11. Main Risks

- Attribution bridge instability
- Noisy external signals entering the decision core too early
- Overly subjective weights without calibration
- Unresolved conflict between platform logic and business logic
- Scope expansion before the core loop works

## 12. Validation

The system should be evaluated in layers:

### 12.1 Recommendation usability

- recommendation acceptance rate
- clarity of explanation
- rejection reasons

### 12.2 Better-than-manual value

- compare AI-supported actions versus pure manual judgment
- evaluate detection speed and action quality

### 12.3 Business funnel improvement

- registration rate
- application rate
- approval pass rate
- funding rate
- CPA compliance

### 12.4 Response speed

- time to detect trend change
- time to detect competitor change
- time from detection to recommendation

## 13. Implementation Sequence

### Phase 1: Data and attribution foundation

- Ingest core platform data
- Ingest internal funnel events
- Build touchpoint, bridge, and event models
- Stabilize dual attribution

### Phase 2: Keyword asset library and trend monitoring

- Build keyword master
- Build keyword discovery and grouping
- Connect trend, auction, and basic competitor signals

### Phase 3: Rule-based recommendation engine

- Launch daily recommendation package
- Launch hourly anomaly alerts
- Add explanation and risk notes
- Add budget and CPA constraints

### Phase 4: Feedback learning and score calibration

- Track recommendation adoption
- Review post-execution effect
- Adjust weights
- Introduce simple predictive capability

### Phase 5: Advanced expansion

- Incrementality experiments
- deeper third-party aggregator integration
- stronger predictive models
- deeper creative recommendation
- more advanced cross-channel allocation

## 14. Recommendation

Use a broad-data, narrow-decision approach:

- Collect broadly like a future intelligence platform
- Launch narrowly like a practical decision assistant
- Build the closed loop from sensing to feedback first
- Improve the “brain” only after the loop is producing measurable learning

This makes V1 a cross-Web-and-App keyword and bidding decision assistant with strong future expansion potential.
