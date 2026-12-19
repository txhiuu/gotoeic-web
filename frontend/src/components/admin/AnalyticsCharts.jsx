import {
  Chart as ChartJS,
  ArcElement,
  BarElement,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Tooltip,
  Legend,
  Filler,
} from 'chart.js';
import { Bar, Doughnut, Line } from 'react-chartjs-2';
import { EmptyState } from '../common/StatusStates';

ChartJS.register(
  ArcElement,
  BarElement,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Tooltip,
  Legend,
  Filler
);

const SKILL_COLOR_MAP = {
  LISTENING: '#0d9488',
  READING: '#4f46e5',
  SPEAKING: '#e11d48',
  WRITING: '#d97706',
};

export function QuestionSkillDoughnut({ bySkill = [] }) {
  const total = bySkill.reduce((sum, r) => sum + Number(r.count || 0), 0);
  if (total === 0) {
    return <EmptyState title="Chưa có câu hỏi" description="Chưa có dữ liệu phân bố theo kỹ năng." />;
  }

  const labels = bySkill.map((r) => r.label);
  const values = bySkill.map((r) => Number(r.count || 0));
  const colors = labels.map((l) => SKILL_COLOR_MAP[String(l).toUpperCase()] || '#64748b');

  return (
    <div className="h-64 w-full">
      <Doughnut
        data={{
          labels,
          datasets: [
            {
              data: values,
              backgroundColor: colors,
              borderColor: '#ffffff',
              borderWidth: 2,
            },
          ],
        }}
        options={{
          responsive: true,
          maintainAspectRatio: false,
          plugins: {
            legend: { position: 'bottom', labels: { boxWidth: 12, font: { size: 11 } } },
            tooltip: {
              callbacks: {
                label: (ctx) => {
                  const pct = total ? Math.round((ctx.raw * 100) / total) : 0;
                  return ` ${ctx.label}: ${ctx.raw} câu (${pct}%)`;
                },
              },
            },
          },
        }}
      />
    </div>
  );
}

export function QuestionPartBarChart({ byPart = [] }) {
  const total = byPart.reduce((sum, r) => sum + Number(r.count || 0), 0);
  if (total === 0) {
    return <EmptyState title="Chưa có phân bố Part" description="Chưa có câu hỏi thuộc các Part TOEIC." />;
  }

  return (
    <div className="h-64 w-full">
      <Bar
        data={{
          labels: byPart.map((r) => r.label),
          datasets: [
            {
              label: 'Số câu hỏi',
              data: byPart.map((r) => Number(r.count || 0)),
              backgroundColor: '#2563eb',
              borderRadius: 6,
            },
          ],
        }}
        options={{
          responsive: true,
          maintainAspectRatio: false,
          plugins: { legend: { display: false } },
          scales: {
            y: { beginAtZero: true, ticks: { precision: 0, font: { size: 11 } } },
            x: { ticks: { font: { size: 11 } } },
          },
        }}
      />
    </div>
  );
}

export function CompletionTrendChart({ trends = [] }) {
  if (!Array.isArray(trends) || trends.length === 0) {
    return (
      <EmptyState
        title="Chưa có lượt làm bài trong khoảng thời gian này"
        description="Thử mở rộng bộ lọc ngày sang 90 ngày hoặc Tất cả."
      />
    );
  }

  return (
    <div className="h-64 w-full">
      <Line
        data={{
          labels: trends.map((t) => t.date),
          datasets: [
            {
              label: 'Lượt hoàn thành (SUBMITTED)',
              data: trends.map((t) => Number(t.completedAttempts || 0)),
              borderColor: '#0d9488',
              backgroundColor: 'rgba(13, 148, 136, 0.14)',
              fill: true,
              tension: 0.28,
              pointRadius: 4,
            },
          ],
        }}
        options={{
          responsive: true,
          maintainAspectRatio: false,
          plugins: {
            legend: { position: 'bottom', labels: { boxWidth: 12, font: { size: 11 } } },
          },
          scales: {
            y: { beginAtZero: true, ticks: { precision: 0, font: { size: 11 } } },
            x: { ticks: { font: { size: 10 }, maxRotation: 35 } },
          },
        }}
      />
    </div>
  );
}

export function ScoreDistributionBarChart({ distribution = [], sampleSize = 0, barColor = '#4f46e5', unitLabel = 'lượt' }) {
  if (!sampleSize || !Array.isArray(distribution) || distribution.length === 0) {
    return (
      <EmptyState
        title="Chưa có mẫu điểm để vẽ phổ điểm"
        description="Hệ thống chỉ thống kê các lượt làm bài đã chấm hợp lệ, tách biệt theo từng thang điểm."
      />
    );
  }

  return (
    <div className="h-56 w-full">
      <Bar
        data={{
          labels: distribution.map((b) => b.range),
          datasets: [
            {
              label: `Số ${unitLabel}`,
              data: distribution.map((b) => Number(b.count || 0)),
              backgroundColor: barColor,
              borderRadius: 6,
            },
          ],
        }}
        options={{
          responsive: true,
          maintainAspectRatio: false,
          plugins: { legend: { display: false } },
          scales: {
            y: { beginAtZero: true, ticks: { precision: 0, font: { size: 11 } } },
            x: { ticks: { font: { size: 11 } } },
          },
        }}
      />
    </div>
  );
}
