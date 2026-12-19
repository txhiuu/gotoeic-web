import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Mic, PenTool, Eye, X, ArrowRight } from 'lucide-react';
import { questionApi } from '../../api';
import { SW_REFERENCE_TASKS } from '../../utils/constants';

export default function AdminSpeakingWritingPage() {
  const [selectedTask, setSelectedTask] = useState(null);
  const [dbSwCounts, setDbSwCounts] = useState({ speaking: 0, writing: 0 });

  useEffect(() => {
    questionApi
      .list()
      .then((rows) => {
        const list = Array.isArray(rows) ? rows : [];
        setDbSwCounts({
          speaking: list.filter((q) => q.part === 'Speaking').length,
          writing: list.filter((q) => q.part === 'Writing').length,
        });
      })
      .catch(() => {});
  }, []);

  return (
    <div className="space-y-6">
      <div className="grid gap-4 md:grid-cols-2">
        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500">
              <Mic className="h-4 w-4 text-rose-500" /> Speaking (Chuẩn ETS)
            </span>
            <span className="rounded-md bg-rose-50 px-2.5 py-0.5 text-xs font-bold text-rose-700">
              {dbSwCounts.speaking} câu hiện có
            </span>
          </div>
          <div className="mt-2 text-2xl font-extrabold text-slate-900">11 câu · khoảng 20 phút</div>
          <p className="mt-1 text-xs text-slate-500">5 dạng bài · thang điểm 0–200</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-5">
          <div className="flex items-center justify-between">
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500">
              <PenTool className="h-4 w-4 text-amber-600" /> Writing (Chuẩn ETS)
            </span>
            <span className="rounded-md bg-amber-50 px-2.5 py-0.5 text-xs font-bold text-amber-800">
              {dbSwCounts.writing} câu hiện có
            </span>
          </div>
          <div className="mt-2 text-2xl font-extrabold text-slate-900">8 câu · khoảng 60 phút</div>
          <p className="mt-1 text-xs text-slate-500">3 dạng bài · thang điểm 0–200</p>
        </div>
      </div>

      <div className="flex justify-end">
        <Link
          to="/admin/questions"
          className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700"
        >
          Quản lý câu Speaking &amp; Writing <ArrowRight className="h-3.5 w-3.5" />
        </Link>
      </div>

      {/* Speaking Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
        <div className="border-b border-slate-200 px-5 py-3.5 text-sm font-bold text-slate-900">
          Cấu trúc tham khảo TOEIC Speaking
        </div>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
              <tr>
                <th className="px-4 py-3">Câu</th>
                <th className="px-4 py-3">Dạng bài</th>
                <th className="px-4 py-3">Chuẩn bị</th>
                <th className="px-4 py-3">Trả lời</th>
                <th className="px-4 py-3">Thang điểm</th>
                <th className="px-4 py-3 text-right">Đề mẫu</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {SW_REFERENCE_TASKS.speaking.map((t) => (
                <tr key={t.no} className="hover:bg-slate-50/70">
                  <td className="px-4 py-3 font-mono text-xs">{t.no}</td>
                  <td className="px-4 py-3">
                    <div className="font-semibold text-slate-900">{t.vi}</div>
                    <div className="text-xs text-slate-500">{t.name}</div>
                  </td>
                  <td className="px-4 py-3 text-xs">{t.prep}</td>
                  <td className="px-4 py-3 text-xs">{t.resp}</td>
                  <td className="px-4 py-3 text-xs font-semibold">{t.scale}</td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => setSelectedTask({ skill: 'Speaking', ...t })}
                      className="inline-flex rounded-lg border border-blue-200 p-1.5 text-blue-600 hover:bg-blue-50"
                      title="Xem đề mẫu"
                    >
                      <Eye className="h-3.5 w-3.5" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Writing Table */}
      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
        <div className="border-b border-slate-200 px-5 py-3.5 text-sm font-bold text-slate-900">
          Cấu trúc tham khảo TOEIC Writing
        </div>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-500">
              <tr>
                <th className="px-4 py-3">Câu</th>
                <th className="px-4 py-3">Dạng bài</th>
                <th className="px-4 py-3">Thời gian</th>
                <th className="px-4 py-3">Yêu cầu</th>
                <th className="px-4 py-3">Thang điểm</th>
                <th className="px-4 py-3 text-right">Đề mẫu</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {SW_REFERENCE_TASKS.writing.map((t) => (
                <tr key={t.no} className="hover:bg-slate-50/70">
                  <td className="px-4 py-3 font-mono text-xs">{t.no}</td>
                  <td className="px-4 py-3">
                    <div className="font-semibold text-slate-900">{t.vi}</div>
                    <div className="text-xs text-slate-500">{t.name}</div>
                  </td>
                  <td className="px-4 py-3 text-xs">{t.time}</td>
                  <td className="px-4 py-3 text-xs">{t.req}</td>
                  <td className="px-4 py-3 text-xs font-semibold">{t.scale}</td>
                  <td className="px-4 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => setSelectedTask({ skill: 'Writing', ...t })}
                      className="inline-flex rounded-lg border border-blue-200 p-1.5 text-blue-600 hover:bg-blue-50"
                      title="Xem đề mẫu"
                    >
                      <Eye className="h-3.5 w-3.5" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Reference Task Modal */}
      {selectedTask && (
        <div role="dialog" aria-modal="true" className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-2xl rounded-xl border border-slate-200 bg-white p-6 shadow-lg">
            <div className="flex items-start justify-between border-b border-slate-100 pb-3">
              <div>
                <h3 className="text-base font-bold text-slate-900">
                  {selectedTask.skill} · Câu {selectedTask.no}: {selectedTask.vi}
                </h3>
                <p className="text-xs text-slate-500">
                  {selectedTask.skill === 'Speaking'
                    ? `Chuẩn bị ${selectedTask.prep} · Trả lời ${selectedTask.resp} · Thang ${selectedTask.scale}`
                    : `Thời gian ${selectedTask.time} · Thang ${selectedTask.scale}`}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelectedTask(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-4 space-y-3 text-sm">
              <div>
                <div className="text-xs font-semibold text-slate-500">Đề mẫu</div>
                <div className="mt-1 rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs leading-relaxed">
                  {selectedTask.prompt}
                </div>
              </div>
              <div>
                <div className="text-xs font-semibold text-slate-500">Tiêu chí chấm</div>
                <p className="mt-1 text-xs text-slate-700">{selectedTask.criteria}</p>
              </div>
              <div>
                <div className="text-xs font-semibold text-slate-500">Gợi ý làm bài</div>
                <p className="mt-1 text-xs text-slate-700">{selectedTask.tip}</p>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
