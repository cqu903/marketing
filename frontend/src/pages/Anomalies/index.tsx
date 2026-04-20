import { Button, Empty, Typography, Tag } from 'antd';
import { PageContainer, ProTable } from '@ant-design/pro-components';
import type { ProColumns } from '@ant-design/pro-components';
import { useMemo, useState } from 'react';
import dayjs from 'dayjs';
import AnomalyDrawer from '../../components/AnomalyDrawer';
import { fetchAnomalies } from '../../services/anomalies';
import type { AnomalyAlertType, AnomalyItem, AnomalySeverity, AnomalyStatus } from '../../types/anomalies';

type TableFilters = {
  status?: string;
  severity?: string;
  alertType?: string;
};

const STATUS_OPTIONS: Record<string, { text: string; status: 'Processing' | 'Success' | 'Default' }> = {
  open: { text: 'Open', status: 'Processing' },
  resolved: { text: 'Resolved', status: 'Success' },
};

const SEVERITY_OPTIONS: Record<string, { text: string; status: 'Error' | 'Warning' | 'Default' }> = {
  high: { text: 'High', status: 'Error' },
  medium: { text: 'Medium', status: 'Warning' },
  low: { text: 'Low', status: 'Default' },
};

const ALERT_TYPE_OPTIONS: Record<string, { text: string }> = {
  cpa_spike: { text: 'CPA spike' },
  conversion_drop: { text: 'Conversion drop' },
  missing_market_signals: { text: 'Missing market signals' },
};

const STATUS_TAG_COLORS: Record<string, string> = {
  open: 'processing',
  resolved: 'success',
};

const SEVERITY_TAG_COLORS: Record<string, string> = {
  high: 'error',
  medium: 'warning',
  low: 'default',
};

const getInitialFilters = (): TableFilters => {
  const searchParams = new URLSearchParams(window.location.search);
  return {
    status: searchParams.get('status') ?? undefined,
    severity: searchParams.get('severity') ?? undefined,
    alertType: searchParams.get('alertType') ?? undefined,
  };
};

const normalizeFilterValue = (value?: string | string[]) => {
  if (!value) {
    return null;
  }

  if (Array.isArray(value)) {
    return value[0] ?? null;
  }

  return value;
};

const formatDetectedAt = (detectedAt: string) =>
  `${dayjs(detectedAt).format('YYYY-MM-DD HH:mm:ss Z')} (local)`;

const AnomaliesPage = () => {
  const initialFilters = useMemo(() => getInitialFilters(), []);
  const [selectedAnomaly, setSelectedAnomaly] = useState<AnomalyItem | null>(null);
  const [drawerOpen, setDrawerOpen] = useState(false);

  const columns: ProColumns<AnomalyItem>[] = [
    {
      title: 'Anomaly ID',
      dataIndex: 'id',
      width: 100,
      search: false,
      copyable: true,
    },
    {
      title: 'Detected at',
      dataIndex: 'detectedAt',
      width: 240,
      search: false,
      render: (_, record) => formatDetectedAt(record.detectedAt),
    },
    {
      title: 'Alert type',
      dataIndex: 'alertType',
      valueType: 'select',
      valueEnum: ALERT_TYPE_OPTIONS,
    },
    {
      title: 'Severity',
      dataIndex: 'severity',
      valueType: 'select',
      valueEnum: SEVERITY_OPTIONS,
      render: (_, record) => (
        <Tag color={SEVERITY_TAG_COLORS[record.severity] ?? 'default'}>{record.severity}</Tag>
      ),
    },
    {
      title: 'Status',
      dataIndex: 'status',
      valueType: 'select',
      valueEnum: STATUS_OPTIONS,
      render: (_, record) => (
        <Tag color={STATUS_TAG_COLORS[record.status] ?? 'default'}>{record.status}</Tag>
      ),
    },
    {
      title: 'Channel',
      dataIndex: 'channel',
      search: false,
      render: (_, record) => record.channel || '-',
    },
    {
      title: 'Keyword ID',
      dataIndex: 'keywordId',
      search: false,
      render: (_, record) => record.keywordId || '-',
      ellipsis: true,
    },
    {
      title: 'Summary',
      dataIndex: 'summary',
      search: false,
      ellipsis: true,
    },
    {
      title: 'Actions',
      valueType: 'option',
      key: 'actions',
      width: 120,
      render: (_, record) => [
        <Button
          key="inspect"
          type="link"
          onClick={() => {
            setSelectedAnomaly(record);
            setDrawerOpen(true);
          }}
        >
          Inspect
        </Button>,
      ],
    },
  ];

  return (
    <PageContainer title={false} className="console-page">
      <ProTable<AnomalyItem, TableFilters>
        rowKey="id"
        columns={columns}
        form={{ initialValues: initialFilters }}
        pagination={{ defaultPageSize: 20 }}
        request={async (params) => {
          const response = await fetchAnomalies({
            status: normalizeFilterValue(params.status) as AnomalyStatus | null,
            severity: normalizeFilterValue(params.severity) as AnomalySeverity | null,
            alertType: normalizeFilterValue(params.alertType) as AnomalyAlertType | null,
          });

          return {
            data: response.items,
            total: response.items.length,
            success: true,
          };
        }}
        toolbar={{
          title: 'Anomaly monitoring',
        }}
        locale={{
          emptyText: (
            <Empty
              className="console-empty-state"
              image={Empty.PRESENTED_IMAGE_SIMPLE}
              description="No anomalies match the current filters"
            >
              <Typography.Text className="console-empty-hint">
                Try broadening severity, status, or alert-type filters.
              </Typography.Text>
            </Empty>
          ),
        }}
      />

      <AnomalyDrawer
        open={drawerOpen}
        anomaly={selectedAnomaly}
        onClose={() => {
          setDrawerOpen(false);
          setSelectedAnomaly(null);
        }}
      />
    </PageContainer>
  );
};

export default AnomaliesPage;
