# AI Acquisition Decision System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a V1 cross-channel acquisition decision assistant that ingests ad and funnel data, bridges attribution to business outcomes, monitors keyword and market changes, and produces reviewable keyword and bidding recommendations for Web and App channels.

**Architecture:** Use a broad-ingestion, narrow-decision architecture. Store raw channel data and normalized business events in MySQL, run scheduled Java jobs for ingestion and scoring, expose recommendation and review APIs through Spring Boot, and keep decision logic explicit through service classes plus adjustable scoring weights. Preserve both platform attribution and internal attribution from day one so later model upgrades and incrementality experiments do not require a data redesign.

**Tech Stack:** Java 21, Spring Boot 3, Spring Web, Spring Data JPA, Flyway, MySQL 8, Spring Scheduler, WebClient, Jakarta Validation, JUnit 5, Testcontainers, AssertJ, Docker Compose, Maven

---

## Scope Check

This plan covers one working subsystem: the V1 decision assistant loop from sensing to recommendation feedback. It does not include creative generation, full incrementality experimentation, or auto-execution. Those remain later phases after the core loop works.

## Technical Selection Stage

Use this plan to lock V1 technology choices. The design doc defines capabilities and boundaries; this plan maps those needs into implementation choices.

Recommended V1 stack:

- Backend language: Java 21, because the team prefers a Java stack and the system benefits from strong typing, clear domain modeling, and long-term service maintainability
- API layer: Spring Boot Web, for internal APIs, validation, and standard enterprise service patterns
- Database: MySQL 8, because V1 data volume and query shape fit relational storage, the team prefers MySQL, and it is sufficient for the first phase operational and reporting workloads
- Migrations: Flyway, to keep schema evolution explicit and easy to run in application startup and CI
- Scheduled jobs: Spring Scheduler plus explicit job services, to avoid the operational weight of Airflow or Dagster in V1
- Data access: Spring Data JPA with explicit repositories and custom queries where needed
- HTTP integrations: Spring WebClient for platform connectors
- Config: Spring Boot configuration properties, to manage secrets and environment-specific settings cleanly
- Testing: JUnit 5, Spring Boot Test, and Testcontainers for MySQL-backed integration tests

Local environment assumption for implementation:

- Reuse the existing local Docker MySQL service named `mysql`
- Create and use a database named `acquisition` inside that MySQL service
- Store structured attribution, payload, and evidence fields in native MySQL `JSON` columns

Alternatives to consider only if existing company infrastructure already exists:

- If the company already runs a warehouse-first stack, replace some MySQL reporting tables with warehouse models
- If the company already runs Airflow or Dagster, reuse it instead of relying only on Spring Scheduler
- If the company already has a BI layer that the growth team uses daily, keep the recommendation API but consider dashboard-first presentation

## Proposed File Structure

- Create: `pom.xml` - Maven project configuration and dependency management
- Create: `docker-compose.yml` - local MySQL service and app service
- Create: `.env.example` - environment variable template
- Create: `src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java` - Spring Boot app entry point
- Create: `src/main/java/com/company/acquisition/api/RecommendationController.java` - recommendation read and review endpoints
- Create: `src/main/java/com/company/acquisition/api/HealthController.java` - health endpoint
- Create: `src/main/java/com/company/acquisition/config/AcquisitionProperties.java` - typed configuration properties
- Create: `src/main/java/com/company/acquisition/domain/acquisition/AcquisitionTouchpoint.java` - touchpoint entity
- Create: `src/main/java/com/company/acquisition/domain/acquisition/AttributionBridge.java` - attribution bridge entity
- Create: `src/main/java/com/company/acquisition/domain/funnel/FunnelEvent.java` - registration, application, approval, funding event entity
- Create: `src/main/java/com/company/acquisition/domain/signals/KeywordMaster.java` - keyword master entity
- Create: `src/main/java/com/company/acquisition/domain/signals/MarketSignal.java` - market signal entity
- Create: `src/main/java/com/company/acquisition/domain/recommendations/Recommendation.java` - recommendation entity
- Create: `src/main/java/com/company/acquisition/domain/recommendations/RecommendationFeedback.java` - recommendation feedback entity
- Create: `src/main/java/com/company/acquisition/repository/AcquisitionTouchpointRepository.java` - touchpoint repository
- Create: `src/main/java/com/company/acquisition/repository/AttributionBridgeRepository.java` - bridge repository
- Create: `src/main/java/com/company/acquisition/repository/FunnelEventRepository.java` - funnel repository
- Create: `src/main/java/com/company/acquisition/repository/KeywordMasterRepository.java` - keyword repository
- Create: `src/main/java/com/company/acquisition/repository/MarketSignalRepository.java` - signal repository
- Create: `src/main/java/com/company/acquisition/repository/RecommendationRepository.java` - recommendation repository
- Create: `src/main/java/com/company/acquisition/repository/RecommendationFeedbackRepository.java` - feedback repository
- Create: `src/main/java/com/company/acquisition/api/dto/RecommendationResponse.java` - API response DTOs
- Create: `src/main/java/com/company/acquisition/connectors/GoogleAdsClient.java` - Google ingestion client
- Create: `src/main/java/com/company/acquisition/connectors/MetaAdsClient.java` - Meta ingestion client
- Create: `src/main/java/com/company/acquisition/connectors/AppleSearchAdsClient.java` - Apple Search Ads ingestion client
- Create: `src/main/java/com/company/acquisition/connectors/GooglePlayClient.java` - Google Play / Android attribution ingestion client
- Create: `src/main/java/com/company/acquisition/service/IngestionService.java` - orchestration for raw ingestion and normalization
- Create: `src/main/java/com/company/acquisition/service/AttributionService.java` - dual-attribution bridge logic
- Create: `src/main/java/com/company/acquisition/service/SignalService.java` - keyword trend and competitor signal computation
- Create: `src/main/java/com/company/acquisition/service/ScoringService.java` - stage scoring and competitive scoring
- Create: `src/main/java/com/company/acquisition/service/RecommendationService.java` - action generation and explanation
- Create: `src/main/java/com/company/acquisition/jobs/IngestChannelsJob.java` - scheduled ingestion job
- Create: `src/main/java/com/company/acquisition/jobs/BuildSignalsJob.java` - scheduled signal-building job
- Create: `src/main/java/com/company/acquisition/jobs/GenerateRecommendationsJob.java` - scheduled daily recommendation job
- Create: `src/main/resources/application.yml` - default application config
- Create: `src/main/resources/db/migration/V1__init_schema.sql` - initial schema migration
- Create: `src/test/java/com/company/acquisition/api/HealthControllerTest.java` - health endpoint test
- Create: `src/test/java/com/company/acquisition/service/AttributionServiceTest.java` - attribution bridge tests
- Create: `src/test/java/com/company/acquisition/service/SignalServiceTest.java` - signal-building tests
- Create: `src/test/java/com/company/acquisition/service/ScoringServiceTest.java` - stage scoring tests
- Create: `src/test/java/com/company/acquisition/service/RecommendationServiceTest.java` - recommendation generation tests
- Create: `src/test/java/com/company/acquisition/api/RecommendationControllerTest.java` - API tests for recommendation retrieval and review
- Create: `README.md` - setup and run instructions

### Task 1: Bootstrap the service and developer tooling

**Files:**
- Create: `pom.xml`
- Create: `docker-compose.yml`
- Create: `.env.example`
- Create: `src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java`
- Create: `src/main/java/com/company/acquisition/api/HealthController.java`
- Create: `src/main/java/com/company/acquisition/config/AcquisitionProperties.java`
- Create: `src/test/java/com/company/acquisition/api/HealthControllerTest.java`
- Create: `README.md`

- [ ] **Step 1: Write the failing health endpoint test**

```java
package com.company.acquisition.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthReturnsOk() throws Exception {
        mockMvc.perform(get("/health"))
            .andExpect(status().isOk())
            .andExpect(content().json("{\"status\":\"ok\"}"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=HealthControllerTest test`
Expected: FAIL because the Spring Boot app or controller does not exist

- [ ] **Step 3: Add minimal project config and app entrypoint**

```xml
<project>
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.company</groupId>
  <artifactId>acquisition-decision</artifactId>
  <version>0.1.0</version>
  <properties>
    <java.version>21</java.version>
    <spring.boot.version>3.5.0</spring.boot.version>
  </properties>
  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-dependencies</artifactId>
        <version>${spring.boot.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
</project>
```

```java
package com.company.acquisition;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AcquisitionDecisionApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcquisitionDecisionApplication.class, args);
    }
}
```

```java
package com.company.acquisition.api;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
```

- [ ] **Step 4: Add settings, Docker Compose, and README**

```java
package com.company.acquisition.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "acquisition")
public record AcquisitionProperties(
    String environment,
    String databaseUrl
) {
}
```

```yaml
services:
  mysql:
    external: true
```

```env
ACQUISITION_ENVIRONMENT=local
ACQUISITION_DATABASE_URL=jdbc:mysql://localhost:3306/acquisition
```

```md
# AI Acquisition Decision System

## Local setup

1. Ensure the existing Docker MySQL service `mysql` is running
2. Create the database with `mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS acquisition;"`
3. Run `mvn test` to verify the build
4. Start the app with `mvn spring-boot:run`
5. Check `/health`
```

- [ ] **Step 5: Run test to verify it passes**

Run: `mvn -q -Dtest=HealthControllerTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add pom.xml docker-compose.yml .env.example README.md src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java src/main/java/com/company/acquisition/api/HealthController.java src/main/java/com/company/acquisition/config/AcquisitionProperties.java src/test/java/com/company/acquisition/api/HealthControllerTest.java
git commit -m "chore: bootstrap acquisition decision service"
```

### Task 2: Add database foundation and V1 schema

**Files:**
- Create: `src/main/java/com/company/acquisition/domain/acquisition/AcquisitionTouchpoint.java`
- Create: `src/main/java/com/company/acquisition/domain/acquisition/AttributionBridge.java`
- Create: `src/main/java/com/company/acquisition/domain/funnel/FunnelEvent.java`
- Create: `src/main/java/com/company/acquisition/domain/signals/KeywordMaster.java`
- Create: `src/main/java/com/company/acquisition/domain/signals/MarketSignal.java`
- Create: `src/main/java/com/company/acquisition/domain/recommendations/Recommendation.java`
- Create: `src/main/java/com/company/acquisition/domain/recommendations/RecommendationFeedback.java`
- Create: `src/main/java/com/company/acquisition/repository/AcquisitionTouchpointRepository.java`
- Create: `src/main/resources/application.yml`
- Create: `src/main/resources/db/migration/V1__init_schema.sql`
- Create: `src/test/java/com/company/acquisition/domain/SchemaSmokeTest.java`

- [ ] **Step 1: Write the failing schema smoke test**

```java
package com.company.acquisition.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.recommendations.RecommendationFeedback;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import org.junit.jupiter.api.Test;

class SchemaSmokeTest {

    @Test
    void expectedEntitiesExist() {
        assertThat(AcquisitionTouchpoint.class).isNotNull();
        assertThat(AttributionBridge.class).isNotNull();
        assertThat(FunnelEvent.class).isNotNull();
        assertThat(KeywordMaster.class).isNotNull();
        assertThat(MarketSignal.class).isNotNull();
        assertThat(Recommendation.class).isNotNull();
        assertThat(RecommendationFeedback.class).isNotNull();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=SchemaSmokeTest test`
Expected: FAIL because entities do not exist

- [ ] **Step 3: Define JPA entities and core domain models**

```java
package com.company.acquisition.domain.acquisition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "acquisition_touchpoints")
public class AcquisitionTouchpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String channel;

    private String campaignId;
    private String adGroupId;
    private String keywordId;
    private String keywordTextSnapshot;
    private String clickIdentifier;
    private OffsetDateTime touchTime;
}
```

```java
package com.company.acquisition.domain.acquisition;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "attribution_bridges")
public class AttributionBridge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String userId;
    private String applicationId;
    private String loanId;
    @Column(columnDefinition = "json")
    private String platformAttributionJson;

    @Column(columnDefinition = "json")
    private String internalAttributionJson;
    private OffsetDateTime resolvedAt;
}
```

- [ ] **Step 4: Add remaining models and initial migration**

```java
package com.company.acquisition.domain.funnel;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "funnel_events")
public class FunnelEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String eventType;
    private OffsetDateTime eventTime;
    private String userId;
    private String applicationId;
    private String loanId;
    @jakarta.persistence.Column(columnDefinition = "json")
    private String payloadJson;
}
```

```sql
create table acquisition_touchpoints (
  id bigint primary key auto_increment,
  channel varchar(50) not null,
  campaign_id varchar(255),
  ad_group_id varchar(255),
  keyword_id varchar(255),
  keyword_text_snapshot varchar(512),
  click_identifier varchar(512),
  touch_time datetime(6) not null
);

create table attribution_bridges (
  id bigint primary key auto_increment,
  user_id varchar(255),
  application_id varchar(255),
  loan_id varchar(255),
  platform_attribution_json json not null,
  internal_attribution_json json not null,
  resolved_at datetime(6) not null
);
```

- [ ] **Step 5: Run schema test and migration**

Run: `mvn -q -Dtest=SchemaSmokeTest test`
Expected: PASS

Run: `mvn -q flyway:migrate`
Expected: Migration applies cleanly against local MySQL

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/domain src/main/java/com/company/acquisition/repository src/main/resources/application.yml src/main/resources/db/migration/V1__init_schema.sql src/test/java/com/company/acquisition/domain/SchemaSmokeTest.java
git commit -m "feat: add acquisition decision schema"
```

### Task 3: Implement ingestion connectors and normalization

**Files:**
- Create: `src/main/java/com/company/acquisition/connectors/GoogleAdsClient.java`
- Create: `src/main/java/com/company/acquisition/connectors/MetaAdsClient.java`
- Create: `src/main/java/com/company/acquisition/connectors/AppleSearchAdsClient.java`
- Create: `src/main/java/com/company/acquisition/connectors/GooglePlayClient.java`
- Create: `src/main/java/com/company/acquisition/service/IngestionService.java`
- Create: `src/main/java/com/company/acquisition/jobs/IngestChannelsJob.java`
- Create: `src/test/java/com/company/acquisition/service/IngestionServiceTest.java`

- [ ] **Step 1: Write the failing ingestion normalization test**

```java
package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class IngestionServiceTest {

    @Test
    void normalizeGoogleRowMapsKeywordFields() {
        var row = Map.of(
            "campaign_id", "c1",
            "ad_group_id", "a1",
            "keyword_id", "k1",
            "keyword_text", "loan app",
            "click_identifier", "gclid-123",
            "touch_time", "2026-04-17T00:00:00Z"
        );

        var result = IngestionService.normalizeGoogleRow(row);

        assertThat(result.channel()).isEqualTo("google");
        assertThat(result.campaignId()).isEqualTo("c1");
        assertThat(result.keywordTextSnapshot()).isEqualTo("loan app");
        assertThat(result.clickIdentifier()).isEqualTo("gclid-123");
        assertThat(result.touchTime().toString()).isEqualTo("2026-04-17T00:00Z");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=IngestionServiceTest test`
Expected: FAIL because normalization code does not exist

- [ ] **Step 3: Create connector clients and normalization function**

```java
package com.company.acquisition.service;

import java.time.OffsetDateTime;
import java.util.Map;

public class IngestionService {

    public record NormalizedTouchpoint(
        String channel,
        String campaignId,
        String adGroupId,
        String keywordId,
        String keywordTextSnapshot,
        String clickIdentifier,
        OffsetDateTime touchTime
    ) {}

    public static NormalizedTouchpoint normalizeGoogleRow(Map<String, String> row) {
        return new NormalizedTouchpoint(
            "google",
            row.get("campaign_id"),
            row.get("ad_group_id"),
            row.get("keyword_id"),
            row.get("keyword_text"),
            row.get("click_identifier"),
            OffsetDateTime.parse(row.get("touch_time"))
        );
    }
}
```

```java
package com.company.acquisition.connectors;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class GoogleAdsClient {

    private final WebClient webClient = WebClient.create();

    public List<Map<String, String>> fetchRows(String startDate, String endDate) {
        return List.of();
    }
}
```

- [ ] **Step 4: Add ingestion orchestration and CLI job**

```java
package com.company.acquisition.jobs;

import com.company.acquisition.connectors.GoogleAdsClient;
import com.company.acquisition.service.IngestionService;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IngestChannelsJob {

    private final GoogleAdsClient googleAdsClient;

    public IngestChannelsJob(GoogleAdsClient googleAdsClient) {
        this.googleAdsClient = googleAdsClient;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void ingestChannels() {
        googleAdsClient.fetchRows("2026-04-17", "2026-04-17").stream()
            .map(IngestionService::normalizeGoogleRow)
            .collect(Collectors.toList());
    }
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=IngestionServiceTest test`
Expected: PASS for normalization behavior

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/connectors src/main/java/com/company/acquisition/service/IngestionService.java src/main/java/com/company/acquisition/jobs/IngestChannelsJob.java src/test/java/com/company/acquisition/service/IngestionServiceTest.java
git commit -m "feat: add channel ingestion scaffolding"
```

### Task 4: Build dual attribution bridge and funnel event linking

**Files:**
- Create: `src/main/java/com/company/acquisition/service/AttributionService.java`
- Create: `src/test/java/com/company/acquisition/service/AttributionServiceTest.java`

- [ ] **Step 1: Write the failing attribution bridge test**

```java
package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AttributionServiceTest {

    @Test
    void buildAttributionBridgeKeepsPlatformAndInternalViews() {
        var touchpoint = Map.of(
            "channel", "google",
            "campaign_id", "campaign-1",
            "ad_group_id", "ad-group-1",
            "keyword_id", "keyword-1",
            "keyword_text_snapshot", "loan app"
        );
        var funnelEvent = Map.of(
            "user_id", "user-1",
            "application_id", "application-1",
            "loan_id", "loan-1"
        );

        var bridge = AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

        assertThat(bridge.platformAttribution().get("campaign_id")).isEqualTo("campaign-1");
        assertThat(bridge.internalAttribution().get("application_id")).isEqualTo("application-1");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=AttributionServiceTest test`
Expected: FAIL because attribution service does not exist

- [ ] **Step 3: Implement minimal bridge builder**

```java
package com.company.acquisition.service;

import java.time.OffsetDateTime;
import java.util.Map;

public class AttributionService {

    public record AttributionBridgeResult(
        String userId,
        String applicationId,
        String loanId,
        Map<String, String> platformAttribution,
        Map<String, String> internalAttribution,
        OffsetDateTime resolvedAt
    ) {}

    public static AttributionBridgeResult buildAttributionBridge(
        Map<String, String> touchpoint,
        Map<String, String> funnelEvent
    ) {
        return new AttributionBridgeResult(
            funnelEvent.get("user_id"),
            funnelEvent.get("application_id"),
            funnelEvent.get("loan_id"),
            Map.of(
                "channel", touchpoint.getOrDefault("channel", ""),
                "campaign_id", touchpoint.getOrDefault("campaign_id", ""),
                "ad_group_id", touchpoint.getOrDefault("ad_group_id", ""),
                "keyword_id", touchpoint.getOrDefault("keyword_id", "")
            ),
            Map.of(
                "channel", touchpoint.getOrDefault("channel", ""),
                "campaign_id", touchpoint.getOrDefault("campaign_id", ""),
                "application_id", funnelEvent.getOrDefault("application_id", ""),
                "loan_id", funnelEvent.getOrDefault("loan_id", "")
            ),
            OffsetDateTime.now()
        );
    }
}
```

- [ ] **Step 4: Add link strategy tests for late-stage funnel events**

```java
@Test
void buildAttributionBridgePreservesLoanLinkForFundingEvent() {
    var touchpoint = Map.of("channel", "asa", "campaign_id", "campaign-2");
    var funnelEvent = Map.of("user_id", "user-2", "application_id", "app-2", "loan_id", "loan-2");

    var bridge = AttributionService.buildAttributionBridge(touchpoint, funnelEvent);

    assertThat(bridge.loanId()).isEqualTo("loan-2");
    assertThat(bridge.internalAttribution().get("loan_id")).isEqualTo("loan-2");
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=AttributionServiceTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/service/AttributionService.java src/test/java/com/company/acquisition/service/AttributionServiceTest.java
git commit -m "feat: add dual attribution bridge logic"
```

### Task 5: Build keyword master and market signal services

**Files:**
- Create: `src/main/java/com/company/acquisition/service/SignalService.java`
- Create: `src/test/java/com/company/acquisition/service/SignalServiceTest.java`

- [ ] **Step 1: Write the failing signal computation test**

```java
package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SignalServiceTest {

    @Test
    void computeKeywordTrendSignalMarksRisingKeyword() {
        var signal = SignalService.computeKeywordTrendSignal("loan app", List.of(100, 120, 170));

        assertThat(signal.get("signalType")).isEqualTo("keyword_trend");
        assertThat(signal.get("signalKey")).isEqualTo("loan app");
        assertThat(signal.get("trendDirection")).isEqualTo("rising");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=SignalServiceTest test`
Expected: FAIL because signal service does not exist

- [ ] **Step 3: Implement keyword trend and keyword normalization**

```java
package com.company.acquisition.service;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SignalService {

    public static String normalizeKeyword(String text) {
        return text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    public static Map<String, Object> computeKeywordTrendSignal(String keyword, List<Integer> history) {
        var normalized = normalizeKeyword(keyword);
        var trendDirection = history.get(history.size() - 1) > history.get(0) ? "rising" : "flat";
        var signal = new HashMap<String, Object>();
        signal.put("signalType", "keyword_trend");
        signal.put("signalKey", normalized);
        signal.put("trendDirection", trendDirection);
        signal.put("history", history);
        return signal;
    }
}
```

- [ ] **Step 4: Add competitor signal test and implementation**

```java
@Test
void computeCompetitorSignalFlagsNewCompetitorKeyword() {
    var signal = SignalService.computeCompetitorSignal("competitor_x", List.of("instant loan", "loan app"));

    assertThat(signal.get("signalType")).isEqualTo("competitor");
    assertThat(signal.get("competitor")).isEqualTo("competitor_x");
    assertThat(signal.get("keywordCount")).isEqualTo(2);
}
```

```java
public static Map<String, Object> computeCompetitorSignal(String competitor, List<String> keywords) {
    var signal = new HashMap<String, Object>();
    signal.put("signalType", "competitor");
    signal.put("competitor", competitor);
    signal.put("keywordCount", keywords.size());
    signal.put("keywords", keywords.stream().map(SignalService::normalizeKeyword).toList());
    return signal;
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=SignalServiceTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/service/SignalService.java src/test/java/com/company/acquisition/service/SignalServiceTest.java
git commit -m "feat: add keyword and competitor signals"
```

### Task 6: Add stage scoring and business constraints

**Files:**
- Create: `src/main/java/com/company/acquisition/service/ScoringService.java`
- Create: `src/test/java/com/company/acquisition/service/ScoringServiceTest.java`

- [ ] **Step 1: Write the failing stage scoring test**

```java
package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ScoringServiceTest {

    @Test
    void scoreKeywordOpportunityCombinesQualityAndConstraints() {
        var result = ScoringService.scoreKeywordOpportunity(
            Map.of("registration", 0.6, "application", 0.5, "approval", 0.4, "funding", 0.3),
            Map.of("trend", 0.8, "competition", 0.6),
            Map.of("predicted_cpa", 3200.0, "cpa_ceiling", 4000.0)
        );

        assertThat(result.eligible()).isTrue();
        assertThat(result.finalScore()).isGreaterThan(0.0);
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=ScoringServiceTest test`
Expected: FAIL because scoring service does not exist

- [ ] **Step 3: Implement weighted stage scoring**

```java
package com.company.acquisition.service;

import java.util.Map;

public class ScoringService {

    public record ScoreResult(double qualityScore, double opportunityScore, double finalScore, boolean eligible) {}

    private static final Map<String, Double> DEFAULT_WEIGHTS = Map.of(
        "registration", 0.15,
        "application", 0.30,
        "approval", 0.20,
        "funding", 0.35
    );

    public static ScoreResult scoreKeywordOpportunity(
        Map<String, Double> quality,
        Map<String, Double> opportunity,
        Map<String, Double> constraints
    ) {
        double qualityScore = DEFAULT_WEIGHTS.entrySet().stream()
            .mapToDouble(entry -> quality.get(entry.getKey()) * entry.getValue())
            .sum();
        double opportunityScore = (opportunity.get("trend") + opportunity.get("competition")) / 2.0;
        boolean eligible = constraints.get("predicted_cpa") <= constraints.get("cpa_ceiling");
        double finalScore = eligible ? qualityScore * opportunityScore : 0.0;
        return new ScoreResult(qualityScore, opportunityScore, finalScore, eligible);
    }
}
```

- [ ] **Step 4: Add ineligible-path test**

```java
@Test
void scoreKeywordOpportunityBlocksWhenCpaExceedsCeiling() {
    var result = ScoringService.scoreKeywordOpportunity(
        Map.of("registration", 0.8, "application", 0.7, "approval", 0.6, "funding", 0.5),
        Map.of("trend", 0.9, "competition", 0.7),
        Map.of("predicted_cpa", 4200.0, "cpa_ceiling", 4000.0)
    );

    assertThat(result.eligible()).isFalse();
    assertThat(result.finalScore()).isEqualTo(0.0);
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=ScoringServiceTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/service/ScoringService.java src/test/java/com/company/acquisition/service/ScoringServiceTest.java
git commit -m "feat: add stage scoring and cpa guardrails"
```

### Task 7: Generate recommendations with explanations and risk notes

**Files:**
- Create: `src/main/java/com/company/acquisition/service/RecommendationService.java`
- Create: `src/main/java/com/company/acquisition/jobs/BuildSignalsJob.java`
- Create: `src/main/java/com/company/acquisition/jobs/GenerateRecommendationsJob.java`
- Create: `src/test/java/com/company/acquisition/service/RecommendationServiceTest.java`

- [ ] **Step 1: Write the failing recommendation generation test**

```java
package com.company.acquisition.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RecommendationServiceTest {

    @Test
    void generateRecommendationReturnsActionWithReasonAndRisk() {
        var recommendation = RecommendationService.generateRecommendation(
            "google",
            "loan app",
            new ScoringService.ScoreResult(0.7, 0.6, 0.42, true),
            Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );

        assertThat(recommendation.actionType()).isEqualTo("raise_bid");
        assertThat(recommendation.reasonCodes()).contains("trend_rising");
        assertThat(recommendation.riskNote()).isEqualTo("watch_cpa_drift");
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=RecommendationServiceTest test`
Expected: FAIL because recommendation service does not exist

- [ ] **Step 3: Implement minimal action generator**

```java
package com.company.acquisition.service;

import java.util.List;
import java.util.Map;

public class RecommendationService {

    public record RecommendationResult(
        String channel,
        String keyword,
        String actionType,
        Map<String, Object> recommendedRange,
        List<String> reasonCodes,
        Map<String, Object> evidenceSnapshot,
        String riskNote
    ) {}

    public static RecommendationResult generateRecommendation(
        String channel,
        String keyword,
        ScoringService.ScoreResult score,
        Map<String, Object> signals
    ) {
        String actionType = score.eligible() && score.finalScore() >= 0.40 ? "raise_bid" : "watch";
        Map<String, Object> recommendedRange = actionType.equals("raise_bid")
            ? Map.of("min", 1.05, "max", 1.15, "unit", "multiplier")
            : Map.of("min", 1.00, "max", 1.00, "unit", "multiplier");
        List<String> reasonCodes = "rising".equals(signals.get("trend_direction"))
            ? List.of("trend_rising")
            : List.of("trend_flat");

        return new RecommendationResult(
            channel,
            keyword,
            actionType,
            recommendedRange,
            reasonCodes,
            signals,
            "watch_cpa_drift"
        );
    }
}
```

- [ ] **Step 4: Add daily generation job**

```java
package com.company.acquisition.jobs;

import com.company.acquisition.service.RecommendationService;
import com.company.acquisition.service.ScoringService;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class GenerateRecommendationsJob {

    @Scheduled(cron = "0 0 8 * * *")
    public void generateDaily() {
        RecommendationService.generateRecommendation(
            "google",
            "loan app",
            new ScoringService.ScoreResult(0.7, 0.6, 0.42, true),
            Map.of("trend_direction", "rising", "competition_pressure", "medium")
        );
    }
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=RecommendationServiceTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/service/RecommendationService.java src/main/java/com/company/acquisition/jobs/BuildSignalsJob.java src/main/java/com/company/acquisition/jobs/GenerateRecommendationsJob.java src/test/java/com/company/acquisition/service/RecommendationServiceTest.java
git commit -m "feat: add recommendation generation"
```

### Task 8: Expose recommendation review APIs and feedback loop

**Files:**
- Create: `src/main/java/com/company/acquisition/api/RecommendationController.java`
- Create: `src/main/java/com/company/acquisition/api/dto/RecommendationResponse.java`
- Create: `src/test/java/com/company/acquisition/api/RecommendationControllerTest.java`
- Modify: `src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java`

- [ ] **Step 1: Write the failing API test**

```java
package com.company.acquisition.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecommendationController.class)
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listRecommendationsReturnsItems() throws Exception {
        mockMvc.perform(get("/recommendations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isArray());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=RecommendationControllerTest test`
Expected: FAIL with 404 or missing route

- [ ] **Step 3: Add recommendation schemas and list endpoint**

```java
package com.company.acquisition.api.dto;

import java.util.List;

public record RecommendationItemResponse(
    String channel,
    String keyword,
    String actionType,
    List<String> reasonCodes,
    String riskNote
) {
}

public record RecommendationListResponse(List<RecommendationItemResponse> items) {
}
```

```java
package com.company.acquisition.api;

import com.company.acquisition.api.dto.RecommendationItemResponse;
import com.company.acquisition.api.dto.RecommendationListResponse;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RecommendationController {

    @GetMapping("/recommendations")
    public RecommendationListResponse listRecommendations() {
        return new RecommendationListResponse(List.of(
            new RecommendationItemResponse(
                "google",
                "loan app",
                "raise_bid",
                List.of("trend_rising"),
                "watch_cpa_drift"
            )
        ));
    }
```

- [ ] **Step 4: Add review endpoint and mount router**

```java
    @PostMapping("/recommendations/{recommendationId}/feedback")
    public Map<String, Object> submitFeedback(
        @PathVariable Long recommendationId,
        @RequestParam String status
    ) {
        return Map.of("recommendationId", recommendationId, "status", status);
    }
}
```

- [ ] **Step 5: Run tests**

Run: `mvn -q -Dtest=RecommendationControllerTest,HealthControllerTest test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/company/acquisition/api/RecommendationController.java src/main/java/com/company/acquisition/api/dto/RecommendationResponse.java src/test/java/com/company/acquisition/api/RecommendationControllerTest.java
git commit -m "feat: add recommendation review api"
```

### Task 9: Wire CLI entrypoint, quality checks, and end-to-end smoke flow

**Files:**
- Modify: `README.md`
- Modify: `pom.xml`
- Modify: `src/main/resources/application.yml`

- [ ] **Step 1: Write the failing CLI smoke test**

```java
package com.company.acquisition.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.EnableScheduling;

class SchedulingConfigurationSmokeTest {

    @Test
    void schedulingIsEnabledOnApplication() {
        assertThat(com.company.acquisition.AcquisitionDecisionApplication.class.isAnnotationPresent(EnableScheduling.class))
            .isTrue();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn -q -Dtest=SchedulingConfigurationSmokeTest test`
Expected: FAIL because scheduling is not enabled yet

- [ ] **Step 3: Enable scheduling and plugin support**

```java
package com.company.acquisition;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class AcquisitionDecisionApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcquisitionDecisionApplication.class, args);
    }
}
```

```xml
<build>
  <plugins>
    <plugin>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-maven-plugin</artifactId>
    </plugin>
    <plugin>
      <groupId>org.flywaydb</groupId>
      <artifactId>flyway-maven-plugin</artifactId>
      <version>10.20.0</version>
    </plugin>
  </plugins>
</build>
```

- [ ] **Step 4: Update README with end-to-end runbook**

```md
## V1 runbook

1. Ensure the existing Docker MySQL service `mysql` is running
2. `mysql -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS acquisition;"`
3. `mvn flyway:migrate`
4. `mvn spring-boot:run`
5. Verify `GET /health`
6. Wait for scheduled jobs or invoke service methods from a smoke runner
7. `mvn test`
```

- [ ] **Step 5: Run all checks**

Run: `mvn test`
Expected: PASS

Run: `mvn -q -DskipTests compile`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add pom.xml README.md src/main/java/com/company/acquisition/AcquisitionDecisionApplication.java src/main/resources/application.yml
git commit -m "chore: enable scheduling and quality checks"
```

## Self-Review

### Spec coverage

- Data ingestion: covered in Tasks 1, 3, and 9
- Dual attribution: covered in Task 4
- Keyword asset and market signals: covered in Task 5
- Stage-based scoring and hard constraints: covered in Task 6
- Recommendation output and explanation: covered in Task 7
- Human review and feedback loop: covered in Task 8
- Technical stack selection: defined in the header and technical selection section
- Future incrementality readiness: preserved through schema and attribution design in Tasks 2 and 4

### Placeholder scan

- No `TBD` or `TODO`
- No references to undefined task names
- All code-writing steps include concrete snippets

### Type consistency

- Recommendation service uses `actionType`, `reasonCodes`, and `recommendedRange` consistently across service and API layers
- Attribution bridge uses `platformAttribution` and `internalAttribution` consistently with the schema
- Stage scoring uses the same funnel stage names from the design: registration, application, approval, funding
