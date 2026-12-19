import { Link } from 'react-router-dom';
import { ArrowRight, TrendingUp } from 'lucide-react';
import { useAuth } from '../contexts/AuthContext';
import LeaderboardPanel from '../components/stats/LeaderboardPanel';

export default function LeaderboardPage() {
  const { currentUser } = useAuth();

  return (
    <div className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-extrabold text-[#111936]">
            Bảng xếp hạng học viên GoToeic
          </h1>
          <p className="mt-1 text-sm text-[#5c6580]">
            Tổng hợp thành tích thi thử TOEIC Listening &amp; Reading chính thức trên hệ thống.
          </p>
        </div>

        {currentUser ? (
          <Link
            to="/progress"
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#16204f] px-4 py-2 text-xs font-semibold text-white hover:bg-[#0f1738]"
          >
            <TrendingUp className="h-4 w-4" /> Tiến độ của tôi
          </Link>
        ) : (
          <Link
            to="/login"
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#c5cbe0] bg-white px-4 py-2 text-xs font-semibold text-[#16204f] hover:border-[#16204f]"
          >
            Đăng nhập tham gia thi thử <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        )}
      </div>

      <LeaderboardPanel limit={10} />
    </div>
  );
}
