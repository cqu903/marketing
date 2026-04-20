import { Alert, Descriptions, Drawer, Empty, List, Space, Spin, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import FeedbackForm from '../FeedbackForm';
import type {
  RecommendationFeedbackItem,
  RecommendationFeedbackPayload,
  RecommendationItem,
} from '../../types/recommendations';

type RecommendationDrawerProps = {
  open: boolean;
  recommendation: RecommendationItem | null;
  feedbackItems: RecommendationFeedbackItem[];
  feedbackLoading: boolean;
  feedbackSubmitting: boolean;
  onClose: () => void;
  onSubmitFeedback: (payload: RecommendationFeedbackPayload) => Promise<boolean>;
};

const STATUS_TAG_COLORS: Record<string, string> = {
  generated: 'processing',
  accepted: 'success',
  rejected: 'error',
  implemented: 'default',
};

const renderFeedbackNotes = (item: RecommendationFeedbackItem) => {
  const noteValue = item.feedback?.note;
  const legacyNotesValue = item.feedback?.notes;
  const note =
    typeof noteValue === 'string'
      ? noteValue
      : typeof legacyNotesValue === 'string'
        ? legacyNotesValue
        : '';
  if (!note.trim()) {
    return 'No notes provided';
  }
  return note;
};

const RecommendationDrawer = ({
  open,
  recommendation,
  feedbackItems,
  feedbackLoading,
  feedbackSubmitting,
  onClose,
  onSubmitFeedback,
}: RecommendationDrawerProps) => {
  return (
    <Drawer
      title={recommendation ? `Review recommendation ${recommendation.recommendationId}` : 'Review recommendation'}
      width={560}
      open={open}
      onClose={onClose}
      destroyOnClose
    >
      {recommendation ? (
        <Space direction="vertical" size={20} style={{ width: '100%' }}>
          <Descriptions column={1} size="small" bordered className="console-panel">
            <Descriptions.Item label="Recommendation ID">
              {recommendation.recommendationId}
            </Descriptions.Item>
            <Descriptions.Item label="Recommendation date">
              {dayjs(recommendation.recommendationDate).format('YYYY-MM-DD')}
            </Descriptions.Item>
            <Descriptions.Item label="Channel">{recommendation.channel}</Descriptions.Item>
            <Descriptions.Item label="Keyword">{recommendation.keyword}</Descriptions.Item>
            <Descriptions.Item label="Status">
              <Tag color={STATUS_TAG_COLORS[recommendation.status] ?? 'default'}>
                {recommendation.status}
              </Tag>
            </Descriptions.Item>
            <Descriptions.Item label="Action type">{recommendation.actionType}</Descriptions.Item>
            <Descriptions.Item label="Confidence score">
              {(recommendation.confidenceScore * 100).toFixed(0)}%
            </Descriptions.Item>
            <Descriptions.Item label="Risk note">
              {recommendation.riskNote || 'No risk note'}
            </Descriptions.Item>
            <Descriptions.Item label="Reason codes">
              {recommendation.reasonCodes.length
                ? recommendation.reasonCodes.join(', ')
                : 'No reason codes'}
            </Descriptions.Item>
          </Descriptions>

          <section>
            <Typography.Title level={5}>Feedback history</Typography.Title>
            {feedbackLoading ? (
              <Spin />
            ) : feedbackItems.length ? (
              <List
                dataSource={feedbackItems}
                renderItem={(item) => (
                  <List.Item>
                    <List.Item.Meta
                      title={`${item.decision} by ${item.reviewer}`}
                      description={
                        <Space direction="vertical" size={4}>
                          <Typography.Text type="secondary">
                            {dayjs(item.reviewedAt).format('YYYY-MM-DD HH:mm')}
                          </Typography.Text>
                          <Typography.Text>{renderFeedbackNotes(item)}</Typography.Text>
                        </Space>
                      }
                    />
                  </List.Item>
                )}
              />
            ) : (
              <Empty
                className="console-empty-state"
                description="No feedback has been recorded for this recommendation yet"
                image={Empty.PRESENTED_IMAGE_SIMPLE}
              >
                <Typography.Text className="console-empty-hint">
                  Submit feedback to create the first review history item.
                </Typography.Text>
              </Empty>
            )}
          </section>

          <section>
            <Typography.Title level={5}>Submit feedback</Typography.Title>
            <Alert
              type="info"
              showIcon
              message="Record your decision and optional notes for this recommendation."
            />
            <FeedbackForm
              submitting={feedbackSubmitting}
              onSubmit={onSubmitFeedback}
            />
          </section>
        </Space>
      ) : null}
    </Drawer>
  );
};

export default RecommendationDrawer;
