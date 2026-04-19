import {
  Alert,
  Button,
  Col,
  List,
  Row,
  Space,
  Statistic,
  Tag,
  Typography,
  message,
} from 'antd';
import * as umiMax from '@umijs/max';
import { PageContainer, ProCard } from '@ant-design/pro-components';
import { useEffect, useMemo, useState } from 'react';
import { fetchAnomalies } from '../../services/anomalies';
import { fetchRecommendations } from '../../services/recommendations';
import { fetchSummary } from '../../services/reports';
import type { AnomalyItem } from '../../types/anomalies';
import type { SummaryMetrics } from '../../types/reports';
import type { RecommendationItem } from '../../types/recommendations';

type HistoryLike = {
  push: (path: string) => void;
};

const { history } = umiMax as unknown as { history: HistoryLike };

const RECOMMENDATION_QUERY =
  '?page=0&size=5&sortBy=recommendationDate&sortDirection=desc&status=generated';
const ANOMALY_QUERY = '?status=open';
const ANOMALY_PREVIEW_LIMIT = 5;

const OverviewPage = () => {
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [summary, setSummary] = useState<SummaryMetrics | null>(null);
  const [recommendations, setRecommendations] = useState<RecommendationItem[]>([]);
  const [generatedQueueTotal, setGeneratedQueueTotal] = useState(0);
  const [anomalies, setAnomalies] = useState<AnomalyItem[]>([]);

  useEffect(() => {
    let active = true;

    const loadOverview = async () => {
      setLoading(true);
      try {
        const [summaryData, recommendationData, anomalyData] = await Promise.all([
          fetchSummary(),
          fetchRecommendations(RECOMMENDATION_QUERY),
          fetchAnomalies(ANOMALY_QUERY),
        ]);

        if (!active) {
          return;
        }

        setSummary(summaryData);
        setRecommendations(recommendationData.items);
        setGeneratedQueueTotal(recommendationData.meta.totalItems ?? 0);
        setAnomalies(anomalyData.items);
      } catch (error) {
        if (active) {
          setLoadError(true);
          message.error('Failed to load overview data');
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    };

    void loadOverview();

    return () => {
      active = false;
    };
  }, []);

  const highConfidenceCount = useMemo(
    () => recommendations.filter((item) => item.confidenceScore >= 0.85).length,
    [recommendations],
  );
  const highRiskCount = useMemo(
    () => recommendations.filter((item) => item.riskNote.trim().length > 0).length,
    [recommendations],
  );
  const highSeverityAnomalyCount = useMemo(
    () => anomalies.filter((item) => item.severity.trim().toLowerCase() === 'high').length,
    [anomalies],
  );
  const anomalyPreviewItems = useMemo(
    () => anomalies.slice(0, ANOMALY_PREVIEW_LIMIT),
    [anomalies],
  );

  const metrics = {
    recommendations: summary?.recommendations ?? 0,
    openAnomalies: summary?.openAnomalies ?? anomalies.length,
    recentJobRuns: summary?.recentJobRuns ?? 0,
    highConfidence: highConfidenceCount,
  };

  if (loadError && !loading) {
    return (
      <PageContainer title={false}>
        <ProCard>
          <Alert
            type="error"
            showIcon
            message="Overview data failed to load"
            description="We could not load the latest overview metrics. Please refresh and try again."
          />
        </ProCard>
      </PageContainer>
    );
  }

  return (
    <PageContainer title={false}>
      <Space direction="vertical" size={16} style={{ width: '100%' }}>
        <ProCard
          title={
            <Typography.Title level={2}>
              {generatedQueueTotal} generated recommendations ready for review
            </Typography.Title>
          }
          loading={loading}
          extra={
            <Space wrap>
              <Button
                type="primary"
                onClick={() => history.push('/recommendations?status=generated')}
              >
                View generated recommendation queue
              </Button>
              <Button onClick={() => history.push('/recommendations')}>
                View all recommendations
              </Button>
            </Space>
          }
        >
          <Space wrap size={[8, 8]}>
            <Tag color="blue">High confidence in preview: {highConfidenceCount}</Tag>
            <Tag color="volcano">High risk in preview: {highRiskCount}</Tag>
            <Tag color="gold">Open anomalies: {metrics.openAnomalies}</Tag>
          </Space>
        </ProCard>

        <Row gutter={[16, 16]}>
          <Col xs={24} sm={12} lg={6}>
            <ProCard>
              <Statistic title="Recommendations" value={metrics.recommendations} />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard>
              <Statistic title="Open anomalies" value={metrics.openAnomalies} />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard>
              <Statistic
                title="High confidence (preview)"
                value={metrics.highConfidence}
              />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard>
              <Statistic title="Recent job runs" value={metrics.recentJobRuns} />
            </ProCard>
          </Col>
        </Row>

        <Row gutter={[16, 16]}>
          <Col xs={24} lg={14}>
            <ProCard
              title="Recommendation queue preview"
              extra={
                <Space wrap>
                  <Button size="small" onClick={() => history.push('/recommendations?status=generated')}>
                    Generated
                  </Button>
                  <Button size="small" onClick={() => history.push('/recommendations?channel=google')}>
                    Google
                  </Button>
                  <Button
                    size="small"
                    onClick={() => history.push('/recommendations?actionType=raise_bid')}
                  >
                    Raise bid
                  </Button>
                </Space>
              }
            >
              <List
                dataSource={recommendations}
                locale={{ emptyText: loading ? 'Loading recommendations...' : 'No recommendations' }}
                renderItem={(item) => (
                  <List.Item>
                    <List.Item.Meta
                      title={`${item.keyword} · ${item.actionType}`}
                      description={
                        <Space size={[8, 8]} wrap>
                          <Tag>{item.channel}</Tag>
                          <Tag color="processing">Status {item.status}</Tag>
                          <Tag color={item.confidenceScore >= 0.85 ? 'green' : 'default'}>
                            Confidence {(item.confidenceScore * 100).toFixed(0)}%
                          </Tag>
                          <span>{item.riskNote}</span>
                          <Button
                            size="small"
                            onClick={() =>
                              history.push(
                                `/recommendations?status=${encodeURIComponent(item.status)}&keyword=${encodeURIComponent(item.keyword)}`,
                              )
                            }
                          >
                            Review recommendation
                          </Button>
                        </Space>
                      }
                    />
                  </List.Item>
                )}
              />
            </ProCard>
          </Col>

          <Col xs={24} lg={10}>
            <ProCard title="Anomaly summary">
              <Space direction="vertical" size={12} style={{ width: '100%' }}>
                <Alert
                  type={highSeverityAnomalyCount > 0 ? 'error' : 'success'}
                  showIcon
                  message={`${highSeverityAnomalyCount} high-severity anomalies`}
                  description={`${metrics.openAnomalies} open anomalies need follow-up`}
                />
                <List
                  size="small"
                  dataSource={anomalyPreviewItems}
                  locale={{ emptyText: loading ? 'Loading anomalies...' : 'No open anomalies' }}
                  renderItem={(item) => <List.Item>{item.summary}</List.Item>}
                />
              </Space>
            </ProCard>
          </Col>
        </Row>
      </Space>
    </PageContainer>
  );
};

export default OverviewPage;
