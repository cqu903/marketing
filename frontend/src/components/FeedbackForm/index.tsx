import { Button, Form, Input, Radio, Space } from 'antd';
import type { RecommendationFeedbackPayload } from '../../types/recommendations';

type FeedbackFormValues = {
  decision: string;
  reviewer?: string;
  notes?: string;
};

type FeedbackFormProps = {
  submitting: boolean;
  onSubmit: (payload: RecommendationFeedbackPayload) => Promise<void>;
};

const FeedbackForm = ({ submitting, onSubmit }: FeedbackFormProps) => {
  const [form] = Form.useForm<FeedbackFormValues>();

  const handleFinish = async (values: FeedbackFormValues) => {
    try {
      await onSubmit({
        decision: values.decision,
        reviewer: values.reviewer?.trim(),
        feedback: {
          notes: values.notes?.trim() ?? '',
        },
      });
      form.resetFields(['decision', 'reviewer', 'notes']);
    } catch {
      // Keep the user input intact so the reviewer can retry submission.
    }
  };

  return (
    <Form<FeedbackFormValues>
      form={form}
      layout="vertical"
      initialValues={{ decision: 'accept', reviewer: '', notes: '' }}
      onFinish={handleFinish}
    >
      <Form.Item name="decision" label="Decision" rules={[{ required: true }]}> 
        <Radio.Group>
          <Space direction="vertical">
            <Radio value="accept">Accept</Radio>
            <Radio value="reject">Reject</Radio>
          </Space>
        </Radio.Group>
      </Form.Item>
      <Form.Item name="reviewer" label="Reviewer" rules={[{ required: true, whitespace: true }]}> 
        <Input placeholder="Enter reviewer name" />
      </Form.Item>
      <Form.Item name="notes" label="Notes">
        <Input.TextArea rows={4} placeholder="Add context for this decision" />
      </Form.Item>
      <Button type="primary" htmlType="submit" loading={submitting}>
        Submit feedback
      </Button>
    </Form>
  );
};

export default FeedbackForm;
