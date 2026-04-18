package com.company.acquisition.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.company.acquisition.domain.alerts.AnomalyAlert;
import com.company.acquisition.domain.acquisition.AcquisitionTouchpoint;
import com.company.acquisition.domain.acquisition.AttributionBridge;
import com.company.acquisition.domain.funnel.FunnelEvent;
import com.company.acquisition.domain.ops.JobRun;
import com.company.acquisition.domain.recommendations.Recommendation;
import com.company.acquisition.domain.recommendations.RecommendationFeedback;
import com.company.acquisition.domain.signals.KeywordMaster;
import com.company.acquisition.domain.signals.MarketSignal;
import com.company.acquisition.repository.AcquisitionTouchpointRepository;
import com.company.acquisition.repository.AnomalyAlertRepository;
import com.company.acquisition.repository.AttributionBridgeRepository;
import com.company.acquisition.repository.FunnelEventRepository;
import com.company.acquisition.repository.JobRunRepository;
import com.company.acquisition.repository.KeywordMasterRepository;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.jpa.repository.JpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.company.acquisition.AcquisitionDecisionApplication;

class SchemaSmokeTest {

    @Test
    void domainClassesAreJpaEntitiesWithPrimaryKeys() {
        assertJpaEntity(AcquisitionTouchpoint.class, "acquisition_touchpoints");
        assertJpaEntity(AttributionBridge.class, "attribution_bridges");
        assertJpaEntity(FunnelEvent.class, "funnel_events");
        assertJpaEntity(KeywordMaster.class, "keyword_master");
        assertJpaEntity(MarketSignal.class, "market_signals");
        assertJpaEntity(AnomalyAlert.class, "anomaly_alerts");
        assertJpaEntity(JobRun.class, "job_runs");
        assertJpaEntity(Recommendation.class, "recommendations");
        assertJpaEntity(RecommendationFeedback.class, "recommendation_feedback");
    }

    @Test
    void jsonBackedFieldsUseMysqlJsonColumnDefinition() throws Exception {
        assertJsonColumn(AcquisitionTouchpoint.class, "rawPayloadJson");
        assertJsonColumn(AttributionBridge.class, "platformAttributionJson");
        assertJsonColumn(AttributionBridge.class, "internalAttributionJson");
        assertJsonColumn(FunnelEvent.class, "payloadJson");
        assertJsonColumn(KeywordMaster.class, "metadataJson");
        assertJsonColumn(MarketSignal.class, "metricsJson");
        assertJsonColumn(AnomalyAlert.class, "detailsJson");
        assertJsonColumn(JobRun.class, "detailsJson");
        assertJsonColumn(Recommendation.class, "reasonCodesJson");
        assertJsonColumn(Recommendation.class, "recommendationPayloadJson");
        assertJsonColumn(RecommendationFeedback.class, "feedbackJson");
    }

    @Test
    void touchpointRepositoryUsesSpringDataJpaContract() {
        assertThat(JpaRepository.class.isAssignableFrom(AcquisitionTouchpointRepository.class)).isTrue();
    }

    @Test
    void missingRepositoriesUseSpringDataJpaContractsForCoreV1Flows() {
        assertThat(JpaRepository.class.isAssignableFrom(FunnelEventRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(AttributionBridgeRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(KeywordMasterRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(AnomalyAlertRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(JobRunRepository.class)).isTrue();
    }

    @Test
    void v1SchemaContainsCoreTablesAndNativeJsonColumns() throws IOException {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V1__init_schema.sql"));

        assertThat(sql).contains("CREATE TABLE acquisition_touchpoints");
        assertThat(sql).contains("CREATE TABLE attribution_bridges");
        assertThat(sql).contains("CREATE TABLE funnel_events");
        assertThat(sql).contains("CREATE TABLE keyword_master");
        assertThat(sql).contains("CREATE TABLE market_signals");
        assertThat(sql).contains("CREATE TABLE recommendations");
        assertThat(sql).contains("CREATE TABLE recommendation_feedback");
        assertThat(sql).contains("platform_attribution_json JSON");
        assertThat(sql).contains("internal_attribution_json JSON");
        assertThat(sql).contains("payload_json JSON");
        assertThat(sql).contains("reason_codes_json JSON");
        assertThat(sql).contains("recommendation_payload_json JSON");
        assertThat(sql.toUpperCase()).doesNotContain("IF NOT EXISTS");
    }

    @Test
    void touchpointExpansionMigrationAddsDecisionInputColumns() throws IOException, Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V5__expand_touchpoint_context.sql"));

        assertThat(sql).contains("ALTER TABLE acquisition_touchpoints");
        assertThat(sql).contains("creative_id");
        assertThat(sql).contains("device_platform");
        assertThat(sql).contains("geography");
        assertThat(sql).contains("referrer");
        assertThat(sql).contains("attribution_token");

        assertColumnName(AcquisitionTouchpoint.class, "creativeId", "creative_id");
        assertColumnName(AcquisitionTouchpoint.class, "devicePlatform", "device_platform");
        assertColumnName(AcquisitionTouchpoint.class, "geography", "geography");
        assertColumnName(AcquisitionTouchpoint.class, "referrer", "referrer");
        assertColumnName(AcquisitionTouchpoint.class, "attributionToken", "attribution_token");
    }

    @Test
    void touchpointDedupMigrationAddsFingerprintColumnAndUniqueKey() throws IOException, Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V6__add_touchpoint_ingestion_fingerprint.sql"));

        assertThat(sql).contains("ALTER TABLE acquisition_touchpoints");
        assertThat(sql).contains("ingestion_fingerprint");
        assertThat(sql).contains("UNIQUE KEY uk_touchpoints_ingestion_fingerprint");

        assertColumnName(AcquisitionTouchpoint.class, "ingestionFingerprint", "ingestion_fingerprint");
    }

    @Test
    void touchpointPlatformMetricsMigrationAddsRawPlatformMetricColumns() throws IOException, Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V7__add_touchpoint_platform_metrics.sql"));

        assertThat(sql).contains("ALTER TABLE acquisition_touchpoints");
        assertThat(sql).contains("platform_spend");
        assertThat(sql).contains("platform_impressions");
        assertThat(sql).contains("platform_clicks");

        assertColumnName(AcquisitionTouchpoint.class, "platformSpend", "platform_spend");
        assertColumnName(AcquisitionTouchpoint.class, "platformImpressions", "platform_impressions");
        assertColumnName(AcquisitionTouchpoint.class, "platformClicks", "platform_clicks");
    }

    @Test
    void anomalySchemaMigrationAddsAlertTable() throws IOException {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V3__add_anomaly_alerts.sql"));

        assertThat(sql).contains("CREATE TABLE anomaly_alerts");
        assertThat(sql).contains("details_json JSON");
        assertThat(sql).contains("idx_anomaly_alerts_status_detected_at");
    }

    @Test
    void jobRunSchemaMigrationAddsJobRunTable() throws IOException {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V4__add_job_runs.sql"));

        assertThat(sql).contains("CREATE TABLE job_runs");
        assertThat(sql).contains("details_json JSON");
        assertThat(sql).contains("idx_job_runs_finished_at");
    }

    @Test
    void enumLikeColumnsUseExplicitLengthsAndNullability() throws Exception {
        assertColumnShape(FunnelEvent.class, "eventType", false, 64);
        assertColumnShape(KeywordMaster.class, "intentCategory", true, 64);
        assertColumnShape(KeywordMaster.class, "intentType", true, 64);
        assertColumnShape(KeywordMaster.class, "status", false, 64);
        assertColumnShape(Recommendation.class, "actionType", false, 64);
        assertColumnShape(Recommendation.class, "status", false, 32);
        assertColumnShape(RecommendationFeedback.class, "decision", false, 64);
    }

    @Test
    void keywordMasterExpansionMigrationAddsV1KeywordLibraryColumns() throws Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V8__expand_keyword_master.sql"));

        assertThat(sql).contains("ALTER TABLE keyword_master");
        assertThat(sql).contains("normalized_keyword");
        assertThat(sql).contains("raw_keyword_text");
        assertThat(sql).contains("intent_type");
        assertThat(sql).contains("theme");
        assertThat(sql).contains("keyword_cluster");
        assertThat(sql).contains("channel_applicability");
        assertThat(sql).contains("status");

        assertColumnName(KeywordMaster.class, "normalizedKeyword", "normalized_keyword");
        assertColumnName(KeywordMaster.class, "rawKeywordText", "raw_keyword_text");
        assertColumnName(KeywordMaster.class, "intentType", "intent_type");
        assertColumnName(KeywordMaster.class, "theme", "theme");
        assertColumnName(KeywordMaster.class, "keywordCluster", "keyword_cluster");
        assertColumnName(KeywordMaster.class, "channelApplicability", "channel_applicability");
        assertColumnName(KeywordMaster.class, "status", "status");
    }

    @Test
    void marketSignalTypeMigrationAddsSignalTypeColumns() throws Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V9__expand_market_signals_signal_type.sql"));

        assertThat(sql).contains("ALTER TABLE market_signals");
        assertThat(sql).contains("signal_type");
        assertThat(sql).contains("signal_scope");
        assertThat(sql).contains("idx_market_signals_type_date");

        assertColumnName(MarketSignal.class, "signalType", "signal_type");
        assertColumnName(MarketSignal.class, "signalScope", "signal_scope");
    }

    @Test
    void marketSignalSnapshotMigrationAddsWindowAndSnapshotColumns() throws Exception {
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V10__add_market_signal_snapshots.sql"));

        assertThat(sql).contains("ALTER TABLE market_signals");
        assertThat(sql).contains("snapshot_version");
        assertThat(sql).contains("window_start");
        assertThat(sql).contains("window_end");
        assertThat(sql).contains("idx_market_signals_snapshot_version");

        assertColumnName(MarketSignal.class, "snapshotVersion", "snapshot_version");
        assertColumnName(MarketSignal.class, "windowStart", "window_start");
        assertColumnName(MarketSignal.class, "windowEnd", "window_end");
    }

    @Test
    void appFlywayConfigAvoidsUnsafeBaselineOnMigrate() throws IOException {
        String yaml = Files.readString(Path.of("src/main/resources/application.yml"));
        assertThat(yaml).contains("spring:");
        assertThat(yaml).contains("flyway:");
        assertThat(yaml).contains("baseline-on-migrate: false");
    }

    @Test
    void mavenFlywayPluginReadsDatasourceFromEnvironment() throws IOException {
        String pom = Files.readString(Path.of("pom.xml"));
        assertThat(pom).contains("<artifactId>flyway-maven-plugin</artifactId>");
        assertThat(pom).contains("<configFile>${project.basedir}/.env</configFile>");
        assertThat(pom).contains("<locations>");
    }

    @Test
    void envExampleContainsFlywayDefaultsForMavenWorkflow() throws IOException {
        String envExample = Files.readString(Path.of(".env.example"));
        assertThat(envExample).contains("127.0.0.1");
        assertThat(envExample).contains("flyway.url=");
        assertThat(envExample).contains("flyway.user=");
        assertThat(envExample).contains("flyway.password=");
    }

    @Test
    void springDatasourceFallbackUsesLoopbackIp() throws IOException {
        String yaml = Files.readString(Path.of("src/main/resources/application.yml"));
        assertThat(yaml).contains("jdbc:mysql://127.0.0.1:3306/acquisition");
    }

    @Test
    void applicationBootstrapEnablesScheduling() {
        assertThat(AcquisitionDecisionApplication.class.isAnnotationPresent(EnableScheduling.class)).isTrue();
    }

    @Test
    void workflowDocsAndConfigCoverTask9EndToEndSmokeFlow() throws IOException {
        String readme = Files.readString(Path.of("README.md"));
        assertThat(readme).contains("mvn test");
        assertThat(readme).contains("mvn -q flyway:migrate");
        assertThat(readme).contains("mvn -q -DskipTests package");

        String yaml = Files.readString(Path.of("src/main/resources/application.yml"));
        assertThat(yaml).contains("task:");
        assertThat(yaml).contains("scheduling:");
        assertThat(yaml).contains("thread-name-prefix:");

        String pom = Files.readString(Path.of("pom.xml"));
        assertThat(pom).contains("<artifactId>maven-enforcer-plugin</artifactId>");
    }

    private static void assertJpaEntity(Class<?> entityClass, String tableName) {
        assertThat(entityClass.isAnnotationPresent(Entity.class)).isTrue();
        assertThat(entityClass.getAnnotation(Table.class)).isNotNull();
        assertThat(entityClass.getAnnotation(Table.class).name()).isEqualTo(tableName);
        assertThat(hasIdField(entityClass)).isTrue();
        assertThat(hasGeneratedIdField(entityClass)).isTrue();
    }

    private static boolean hasIdField(Class<?> entityClass) {
        for (Field field : entityClass.getDeclaredFields()) {
            if (field.isAnnotationPresent(Id.class)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasGeneratedIdField(Class<?> entityClass) {
        for (Field field : entityClass.getDeclaredFields()) {
            if (field.isAnnotationPresent(Id.class) && field.isAnnotationPresent(GeneratedValue.class)) {
                return true;
            }
        }
        return false;
    }

    private static void assertJsonColumn(Class<?> entityClass, String fieldName) throws Exception {
        Field field = entityClass.getDeclaredField(fieldName);
        Column column = field.getAnnotation(Column.class);
        assertThat(column).isNotNull();
        assertThat(column.columnDefinition().toLowerCase()).isEqualTo("json");
    }

    private static void assertColumnShape(
            Class<?> entityClass,
            String fieldName,
            boolean nullable,
            int length
    ) throws Exception {
        Field field = entityClass.getDeclaredField(fieldName);
        Column column = field.getAnnotation(Column.class);
        assertThat(column).isNotNull();
        assertThat(column.nullable()).isEqualTo(nullable);
        assertThat(column.length()).isEqualTo(length);
    }

    private static void assertColumnName(Class<?> entityClass, String fieldName, String expectedName) throws Exception {
        Field field = entityClass.getDeclaredField(fieldName);
        Column column = field.getAnnotation(Column.class);
        assertThat(column).isNotNull();
        assertThat(column.name()).isEqualTo(expectedName);
    }
}
