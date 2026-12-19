import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler,
} from 'chart.js';
import { Bar, Line } from 'react-chartjs-2';

ChartJS.register(
  CategoryScale,
  LinearScale,
  BarElement,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler,
);

const BASE_GRID_COLOR = 'rgba(148, 163, 184, 0.2)';
const AXIS_TICK_COLOR = '#5c6580';

function formatShortDay(isoDate) {
  if (!isoDate) return '';
  const parts = String(isoDate).split('-');
  if (parts.length === 3) {
    return `${parts[2]}/${parts[1]}`;
  }
  return isoDate;
}

export function StudentTrendChart({ trends = [], metric = 'accuracy' }) {
  const validPoints = (Array.isArray(trends) ? trends : []).filter((p) =>
    metric === 'toeic' ? p.averageToeicLrScore != null : p.accuracyPercent != null,
  );

  if (validPoints.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center rounded-lg border border-dashed border-slate-200 bg-slate-50/70 px-4 text-center text-xs text-[#5c6580]">
        {metric === 'toeic'
          ? 'Chưa có bài thi thử MOCK L&R đủ 2 kỹ năng để vẽ xu hướng điểm TOEIC.'
          : 'Chưa có dữ liệu câu hỏi trắc nghiệm đã chấm trong khoảng thời gian này.'}
      </div>
    );
  }

  const isToeic = metric === 'toeic';
  const data = {
    labels: validPoints.map((p) => formatShortDay(p.date)),
    datasets: [
      {
        label: isToeic ? 'Điểm TOEIC L&R TB' : 'Tỷ lệ chính xác MCQ (%)',
        data: validPoints.map((p) => (isToeic ? p.averageToeicLrScore : p.accuracyPercent)),
        borderColor: isToeic ? '#16204f' : '#0e9384',
        backgroundColor: isToeic ? 'rgba(22, 32, 79, 0.08)' : 'rgba(14, 147, 132, 0.08)',
        borderWidth: 2,
        pointRadius: 4,
        pointHoverRadius: 5,
        fill: true,
        tension: 0.25,
      },
    ],
  };

  const options = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: {
        callbacks: {
          label: (ctx) => {
            const point = validPoints[ctx.dataIndex];
            if (isToeic) {
              return `TOEIC L&R: ${point.averageToeicLrScore}/990 (${point.attemptsCount} lượt)`;
            }
            return `Đúng ${point.accuracyPercent}% (${point.mcqCorrect}/${point.mcqQuestions} câu · ${point.attemptsCount} lượt)`;
          },
        },
      },
    },
    scales: {
      x: {
        grid: { display: false },
        ticks: { color: AXIS_TICK_COLOR, font: { size: 11 } },
      },
      y: {
        beginAtZero: true,
        suggestedMax: isToeic ? 990 : 100,
        grid: { color: BASE_GRID_COLOR },
        ticks: {
          color: AXIS_TICK_COLOR,
          font: { size: 11 },
          callback: (val) => (isToeic ? `${val}` : `${val}%`),
        },
      },
    },
  };

  return (
    <div className="h-64">
      <Line data={data} options={options} />
    </div>
  );
}

export function StudentPartAccuracyChart({ parts = [], weakestPartCode = null }) {
  const rows = (Array.isArray(parts) ? parts : []).filter(
    (p) => p.answeredQuestions > 0 && p.accuracyPercent != null,
  );

  if (rows.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center rounded-lg border border-dashed border-slate-200 bg-slate-50/70 px-4 text-center text-xs text-[#5c6580]">
        Chưa có dữ liệu trả lời trắc nghiệm theo Part TOEIC trong giai đoạn này.
      </div>
    );
  }

  const data = {
    labels: rows.map((p) => p.partCode),
    datasets: [
      {
        label: 'Tỷ lệ chính xác (%)',
        data: rows.map((p) => p.accuracyPercent),
        backgroundColor: rows.map((p) => {
          if (weakestPartCode && p.partCode === weakestPartCode) {
            return '#d97706';
          }
          return p.skill === 'LISTENING' ? '#0e9384' : '#3e63dd';
        }),
        borderRadius: 6,
        barThickness: 28,
      },
    ],
  };

  const options = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: {
        callbacks: {
          label: (ctx) => {
            const p = rows[ctx.dataIndex];
            return `${p.partCode} (${p.partName}): ${p.accuracyPercent}% (${p.correctQuestions}/${p.answeredQuestions} câu)`;
          },
        },
      },
    },
    scales: {
      x: {
        grid: { display: false },
        ticks: { color: AXIS_TICK_COLOR, font: { size: 11 } },
      },
      y: {
        beginAtZero: true,
        max: 100,
        grid: { color: BASE_GRID_COLOR },
        ticks: {
          color: AXIS_TICK_COLOR,
          font: { size: 11 },
          callback: (val) => `${val}%`,
        },
      },
    },
  };

  return (
    <div className="h-64">
      <Bar data={data} options={options} />
    </div>
  );
}
