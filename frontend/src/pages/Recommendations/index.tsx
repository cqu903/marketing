import { Button, Empty, Tag, Typography, message } from 'antd';
import { PageContainer, ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { useMemo, useRef, useState } from 'react';
import dayjs from 'dayjs';
import RecommendationDrawer from '../../components/RecommendationDrawer';
import {
  fetchRecommendationFeedback,
  fetchRecommendations,
  submitRecommendationFeedback,
} from '../../services/recommendations';
import type {
  RecommendationFeedbackItem,
  RecommendationFeedbackPayload,
  RecommendationItem,
  RecommendationQueryParams,
} from '../../types/recommendations';

type TableFilters = {
  status?: string;
  channel?: string;
  actionType?: string;
  keyword?: string;
};

const DEFAULT_QUERY: Required<Pick<RecommendationQueryParams, 'sortBy' | 'sortDirection'>> = {
  sortBy: 'recommendationDate',
  sortDirection: 'desc',
};

const STATUS_TAG_COLORS: Record<string, string> = {
  generated: 'processing',
  accepted: 'success',
  rejected: 'error',
  implemented: 'default',
};

const ACTION_TYPE_OPTIONS: Record<string, { text: string }> = {
  raise_bid: { text: 'Raise bid' },
  scale_app_bid: { text: 'Scale app bid' },
  watch: { text: 'Watch' },
  lower_bid: { text: 'Lower bid' },
  pause_keyword: { text: 'Pause keyword' },
};

const getInitialFilters = (): TableFilters => {
  const searchParams = new URLSearchParams(window.location.search);
  return {
    status: searchParams.get('status') ?? undefined,
    channel: searchParams.get('channel') ?? undefined,
    actionType: searchParams.get('actionType') ?? undefined,
    keyword: searchParams.get('keyword') ?? undefined,
  };
};

const resolveSort = (
  sorter: Record<string, 'ascend' | 'descend' | null> | undefined,
): Required<Pick<RecommendationQueryParams, 'sortBy' | 'sortDirection'>> => {
  if (!sorter) {
    return DEFAULT_QUERY;
  }

  const appliedSort = Object.entries(sorter).find(([, order]) => order);
  if (!appliedSort) {
    return DEFAULT_QUERY;
  }

  return {
    sortBy: appliedSort[0],
    sortDirection: appliedSort[1] === 'ascend' ? 'asc' : 'desc',
  };
};

const RecommendationsPage = () => {
  const actionRef = useRef<ActionType>();
  const latestFeedbackRequestRef = useRef(0);
  const activeRecommendationIdRef = useRef<string | null>(null);
  const initialFilters = useMemo(() => getInitialFilters(), []);
  const [reviewTarget, setReviewTarget] = useState<RecommendationItem | null>(null);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [feedbackLoading, setFeedbackLoading] = useState(false);
  const [feedbackSubmitting, setFeedbackSubmitting] = useState(false);
  const [feedbackItems, setFeedbackItems] = useState<RecommendationFeedbackItem[]>([]);

  const isStaleFeedbackRequest = (requestId: number, recommendationId: string) =>
    requestId !== latestFeedbackRequestRef.current ||
    activeRecommendationIdRef.current !== recommendationId;

  const loadFeedbackHistory = async (
    recommendationId: string,
    options: { showError: boolean } = { showError: true },
  ) => {
    const requestId = latestFeedbackRequestRef.current + 1;
    latestFeedbackRequestRef.current = requestId;
    setFeedbackLoading(true);
    try {
      const response = await fetchRecommendationFeedback(recommendationId);
      if (isStaleFeedbackRequest(requestId, recommendationId)) {
        return { ok: false, stale: true };
      }
      setFeedbackItems(response.items);
      return { ok: true, stale: false };
    } catch (error) {
      if (isStaleFeedbackRequest(requestId, recommendationId)) {
        return { ok: false, stale: true };
      }
      if (options.showError) {
        message.error('Failed to load recommendation feedback');
      }
      return { ok: false, stale: false };
    } finally {
      if (requestId === latestFeedbackRequestRef.current) {
        setFeedbackLoading(false);
      }
    }
  };

  const handleReview = async (item: RecommendationItem) => {
    activeRecommendationIdRef.current = item.recommendationId;
    setReviewTarget(item);
    setDrawerOpen(true);
    setFeedbackItems([]);
    const result = await loadFeedbackHistory(item.recommendationId);
    if (!result.ok && !result.stale) {
      setFeedbackItems([]);
    }
  };

  const handleSubmitFeedback = async (payload: RecommendationFeedbackPayload) => {
    if (!reviewTarget) {
      return false;
    }

    const recommendationId = reviewTarget.recommendationId;
    setFeedbackSubmitting(true);
    try {
      await submitRecommendationFeedback(recommendationId, payload);
      message.success('Feedback submitted');
      const refreshResult = await loadFeedbackHistory(recommendationId, { showError: false });
      if (!refreshResult.ok && !refreshResult.stale) {
        message.warning('Feedback saved, but latest feedback history could not be refreshed');
      }
      actionRef.current?.reload();
      return true;
    } catch (error) {
      message.error('Failed to submit recommendation feedback');
      return false;
    } finally {
      setFeedbackSubmitting(false);
    }
  };

  const columns: ProColumns<RecommendationItem>[] = [
    {
      title: 'Recommendation ID',
      dataIndex: 'recommendationId',
      width: 180,
      copyable: true,
      search: false,
    },
    {
      title: 'Recommendation date',
      dataIndex: 'recommendationDate',
      sorter: true,
      width: 180,
      search: false,
      render: (_, record) => dayjs(record.recommendationDate).format('YYYY-MM-DD'),
    },
    {
      title: 'Keyword',
      dataIndex: 'keyword',
      ellipsis: true,
      copyable: true,
    },
    {
      title: 'Channel',
      dataIndex: 'channel',
      valueType: 'select',
      valueEnum: {
        google: { text: 'Google' },
        meta: { text: 'Meta' },
        apple_search_ads: { text: 'Apple Search Ads' },
        google_play: { text: 'Google Play' },
      },
    },
    {
      title: 'Status',
      dataIndex: 'status',
      valueType: 'select',
      valueEnum: {
        generated: { text: 'Generated', status: 'Processing' },
        accepted: { text: 'Accepted', status: 'Success' },
        rejected: { text: 'Rejected', status: 'Error' },
        implemented: { text: 'Implemented', status: 'Default' },
      },
      render: (_, record) => (
        <Tag color={STATUS_TAG_COLORS[record.status] ?? 'default'}>{record.status}</Tag>
      ),
    },
    {
      title: 'Action type',
      dataIndex: 'actionType',
      valueType: 'select',
      valueEnum: ACTION_TYPE_OPTIONS,
    },
    {
      title: 'Confidence',
      dataIndex: 'confidenceScore',
      search: false,
      render: (_, record) => `${(record.confidenceScore * 100).toFixed(0)}%`,
    },
    {
      title: 'Reason summary',
      dataIndex: 'reasonCodes',
      search: false,
      render: (_, record) =>
        record.reasonCodes.length ? record.reasonCodes.join(', ') : 'No reason codes',
    },
    {
      title: 'Risk note',
      dataIndex: 'riskNote',
      search: false,
      ellipsis: true,
    },
    {
      title: 'Actions',
      valueType: 'option',
      key: 'actions',
      width: 120,
      render: (_, record) => [
        <Button key="review" type="link" onClick={() => void handleReview(record)}>
          Review
        </Button>,
      ],
    },
  ];

  return (
    <PageContainer title={false} className="console-page">
      <ProTable<RecommendationItem, TableFilters>
        actionRef={actionRef}
        rowKey="recommendationId"
        columns={columns}
        form={{ initialValues: initialFilters }}
        pagination={{ defaultPageSize: 20 }}
        request={async (params, sorter) => {
          const { sortBy, sortDirection } = resolveSort(
            sorter as Record<string, 'ascend' | 'descend' | null>,
          );

          const response = await fetchRecommendations({
            page: (params.current ?? 1) - 1,
            size: params.pageSize ?? 20,
            sortBy,
            sortDirection,
            status: params.status ?? null,
            channel: params.channel ?? null,
            actionType: params.actionType ?? null,
            keyword: params.keyword ?? null,
          });

          return {
            data: response.items,
            total: response.meta.totalItems,
            success: true,
          };
        }}
        toolbar={{
          title: 'Recommendations review queue',
        }}
        locale={{
          emptyText: (
            <Empty
              className="console-empty-state"
              image={Empty.PRESENTED_IMAGE_SIMPLE}
              description="No recommendations match the current filters"
            >
              <Typography.Text className="console-empty-hint">
                Try clearing one or more filters to broaden the queue.
              </Typography.Text>
            </Empty>
          ),
        }}
      />

      <RecommendationDrawer
        open={drawerOpen}
        recommendation={reviewTarget}
        feedbackItems={feedbackItems}
        feedbackLoading={feedbackLoading}
        feedbackSubmitting={feedbackSubmitting}
        onClose={() => {
          latestFeedbackRequestRef.current += 1;
          activeRecommendationIdRef.current = null;
          setFeedbackLoading(false);
          setDrawerOpen(false);
          setReviewTarget(null);
          setFeedbackItems([]);
        }}
        onSubmitFeedback={handleSubmitFeedback}
      />
    </PageContainer>
  );
};

export default RecommendationsPage;
