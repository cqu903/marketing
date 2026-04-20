import { Alert, Col, Empty, List, Row, Space, Statistic, Tag, Typography, message } from 'antd';
import { PageContainer, ProCard } from '@ant-design/pro-components';
import { useEffect, useMemo, useState } from 'react';
import { fetchAnomalies } from '../../services/anomalies';
import { fetchRecommendations } from '../../services/recommendations';
import { fetchSummary } from '../../services/reports';
import type { AnomalyItem } from '../../types/anomalies';
import type { SummaryMetrics } from '../../types/reports';
import type {
  RecommendationItem,
  RecommendationQueryParams,
  RecommendationResponse,
} from '../../types/recommendations';

const RECOMMENDATION_BREAKDOWN_QUERY: RecommendationQueryParams = {
  page: 0,
  size: 200,
  sortBy: 'recommendationDate',
  sortDirection: 'desc',
  status: null,
  channel: null,
  actionType: null,
  keyword: null,
};

type StatusCount = {
  status: string;
  count: number;
};

const normalizeStatus = (status: string) => {
  const normalized = status.trim().toLowerCase();
  return normalized || 'unknown';
};

const formatStatusLabel = (status: string) =>
  status
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');

const buildStatusBreakdown = (items: { status: string }[]) => {
  const counts = items.reduce<Record<string, number>>((acc, item) => {
    const key = normalizeStatus(item.status);
    acc[key] = (acc[key] ?? 0) + 1;
    return acc;
  }, {});

  return Object.entries(counts)
    .map(([status, count]) => ({ status, count }))
    .sort((left, right) => right.count - left.count);
};

type RecommendationAggregationResult = {
  items: RecommendationItem[];
  partialFailure: boolean;
};

const fetchRecommendationPages = async () => {
  const firstPage = await fetchRecommendations(RECOMMENDATION_BREAKDOWN_QUERY);
  const totalPages = Math.max(firstPage.meta.totalPages, 1);

  if (totalPages === 1) {
    return {
      items: firstPage.items,
      partialFailure: false,
    } satisfies RecommendationAggregationResult;
  }

  const pageRequests: Promise<RecommendationResponse>[] = [];
  for (let page = 1; page < totalPages; page += 1) {
    pageRequests.push(
      fetchRecommendations({
        ...RECOMMENDATION_BREAKDOWN_QUERY,
        page,
      }),
    );
  }

  const nextPageResults = await Promise.allSettled(pageRequests);
  const partialFailure = nextPageResults.some((result) => result.status === 'rejected');
  const nextPageItems = nextPageResults
    .filter((result): result is PromiseFulfilledResult<RecommendationResponse> => result.status === 'fulfilled')
    .map((result) => result.value.items)
    .flat();

  return {
    items: [...firstPage.items, ...nextPageItems],
    partialFailure,
  } satisfies RecommendationAggregationResult;
};

const ReportsPage = () => {
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [summary, setSummary] = useState<SummaryMetrics | null>(null);
  const [recommendations, setRecommendations] = useState<RecommendationItem[]>([]);
  const [anomalies, setAnomalies] = useState<AnomalyItem[]>([]);

  useEffect(() => {
    let active = true;

    const loadReports = async () => {
      setLoading(true);
      setLoadError(false);
      const [summaryResult, recommendationsResult, anomaliesResult] = await Promise.allSettled([
        fetchSummary(),
        fetchRecommendationPages(),
        fetchAnomalies(),
      ]);

      if (!active) {
        return;
      }

      let hasLoadError = false;
      if (summaryResult.status === 'fulfilled') {
        setSummary(summaryResult.value);
      } else {
        setSummary(null);
        hasLoadError = true;
      }

      if (recommendationsResult.status === 'fulfilled') {
        setRecommendations(recommendationsResult.value.items);
        if (recommendationsResult.value.partialFailure) {
          hasLoadError = true;
        }
      } else {
        setRecommendations([]);
        hasLoadError = true;
      }

      if (anomaliesResult.status === 'fulfilled') {
        setAnomalies(anomaliesResult.value.items);
      } else {
        setAnomalies([]);
        hasLoadError = true;
      }

      if (hasLoadError) {
        setLoadError(true);
        message.error('Failed to load report data');
      }

      setLoading(false);
    };

    void loadReports();

    return () => {
      active = false;
    };
  }, []);

  const recommendationStatusBreakdown = useMemo(
    () => buildStatusBreakdown(recommendations),
    [recommendations],
  );
  const anomalyStatusBreakdown = useMemo(() => buildStatusBreakdown(anomalies), [anomalies]);

  const metrics = {
    recommendations: summary?.recommendations ?? recommendations.length,
    anomalies: summary?.anomalies ?? anomalies.length,
    openAnomalies: summary?.openAnomalies ?? anomalyStatusBreakdown.find((item) => item.status === 'open')?.count ?? 0,
    recentJobRuns: summary?.recentJobRuns ?? 0,
  };

  return (
    <PageContainer title={false} className="console-page">
      <Space direction="vertical" size={16} style={{ width: '100%' }}>
        {loadError ? (
          <Alert
            type="error"
            showIcon
            message="Report data may be incomplete"
            description="Some report widgets may show fallback values. Refresh to try loading again."
          />
        ) : null}

        <Row gutter={[16, 16]}>
          <Col xs={24} sm={12} lg={6}>
            <ProCard loading={loading} className="console-panel">
              <Statistic title="Recommendations" value={metrics.recommendations} />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard loading={loading} className="console-panel">
              <Statistic title="Anomalies" value={metrics.anomalies} />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard loading={loading} className="console-panel">
              <Statistic title="Open anomalies" value={metrics.openAnomalies} />
            </ProCard>
          </Col>
          <Col xs={24} sm={12} lg={6}>
            <ProCard loading={loading} className="console-panel">
              <Statistic title="Recent job runs" value={metrics.recentJobRuns} />
            </ProCard>
          </Col>
        </Row>

        <Row gutter={[16, 16]}>
          <Col xs={24} lg={12}>
            <ProCard title="Recommendation status breakdown" loading={loading} className="console-panel">
              <List<StatusCount>
                dataSource={recommendationStatusBreakdown}
                locale={{
                  emptyText: loading ? (
                    'Loading recommendation breakdown...'
                  ) : (
                    <Empty
                      className="console-empty-state"
                      image={Empty.PRESENTED_IMAGE_SIMPLE}
                      description="No recommendations available for breakdown"
                    />
                  ),
                }}
                renderItem={(item) => (
                  <List.Item>
                    <Space>
                      <Tag color="processing">{item.status}</Tag>
                      <Typography.Text type="secondary">
                        {formatStatusLabel(item.status)}
                      </Typography.Text>
                    </Space>
                    <Typography.Text strong>{item.count}</Typography.Text>
                  </List.Item>
                )}
              />
            </ProCard>
          </Col>
          <Col xs={24} lg={12}>
            <ProCard title="Anomaly status breakdown" loading={loading} className="console-panel">
              <List<StatusCount>
                dataSource={anomalyStatusBreakdown}
                locale={{
                  emptyText: loading ? (
                    'Loading anomaly breakdown...'
                  ) : (
                    <Empty
                      className="console-empty-state"
                      image={Empty.PRESENTED_IMAGE_SIMPLE}
                      description="No anomalies available for breakdown"
                    />
                  ),
                }}
                renderItem={(item) => (
                  <List.Item>
                    <Space>
                      <Tag color={item.status === 'open' ? 'volcano' : 'default'}>{item.status}</Tag>
                      <Typography.Text type="secondary">
                        {formatStatusLabel(item.status)}
                      </Typography.Text>
                    </Space>
                    <Typography.Text strong>{item.count}</Typography.Text>
                  </List.Item>
                )}
              />
            </ProCard>
          </Col>
        </Row>
      </Space>
    </PageContainer>
  );
};

export default ReportsPage;
