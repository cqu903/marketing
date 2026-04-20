import { Descriptions, Drawer, Typography } from 'antd';
import dayjs from 'dayjs';
import type { AnomalyItem } from '../../types/anomalies';

type AnomalyDrawerProps = {
  open: boolean;
  anomaly: AnomalyItem | null;
  onClose: () => void;
};

const formatDetectedAt = (detectedAt: string) =>
  `${dayjs(detectedAt).format('YYYY-MM-DD HH:mm:ss Z')} (local)`;

const AnomalyDrawer = ({ open, anomaly, onClose }: AnomalyDrawerProps) => {
  return (
    <Drawer
      title={anomaly ? `Inspect anomaly #${anomaly.id}` : 'Inspect anomaly'}
      width={560}
      open={open}
      onClose={onClose}
      destroyOnClose
    >
      {anomaly ? (
        <Descriptions column={1} size="small" bordered>
          <Descriptions.Item label="Anomaly ID">{anomaly.id}</Descriptions.Item>
          <Descriptions.Item label="Alert type">{anomaly.alertType}</Descriptions.Item>
          <Descriptions.Item label="Severity">{anomaly.severity}</Descriptions.Item>
          <Descriptions.Item label="Status">{anomaly.status}</Descriptions.Item>
          <Descriptions.Item label="Channel">{anomaly.channel || '-'}</Descriptions.Item>
          <Descriptions.Item label="Keyword ID">{anomaly.keywordId || '-'}</Descriptions.Item>
          <Descriptions.Item label="Detected at">
            {formatDetectedAt(anomaly.detectedAt)}
          </Descriptions.Item>
          <Descriptions.Item label="Summary">{anomaly.summary}</Descriptions.Item>
          <Descriptions.Item label="Details JSON">
            <Typography.Paragraph style={{ marginBottom: 0 }}>
              <pre style={{ margin: 0, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                {JSON.stringify(anomaly.details, null, 2)}
              </pre>
            </Typography.Paragraph>
          </Descriptions.Item>
        </Descriptions>
      ) : null}
    </Drawer>
  );
};

export default AnomalyDrawer;
