import { useState } from 'react';
import { PenTool, Check, Save, Clock, AlertCircle } from 'lucide-react';
import { examApi } from '../../api';
import { countWords } from '../../utils/format';

function parseKeywords(raw) {
  if (!raw) return [];
  return String(raw)
    .split(/[/,;]+/)
    .map((k) => k.trim())
    .filter(Boolean);
}

function checkKeywordUsed(text, kw) {
  const cleanText = String(text || '').toLowerCase();
  const cleanKw = String(kw || '').toLowerCase().replace(/[^a-z\s]/g, '').trim();
  if (!cleanKw || !cleanText) return false;
  const stem = cleanKw.length >= 4 ? cleanKw.slice(0, cleanKw.length - 1) : cleanKw;
  return cleanText.includes(stem);
}

export default function WritingTaskPanel({
  question,
  examId,
  attemptKey,
  value = '',
  isAuthenticated,
  onChangeText,
}) {
  const [saving, setSaving] = useState(false);
  const [saveMessage, setSaveMessage] = useState('');
  const [saveError, setSaveError] = useState('');

  const taskNo = Number(question.taskNumber) || 1;
  const keywords = parseKeywords(question.swRequirements);
  const words = countWords(value);
  const isEssay = taskNo === 8;
  const minEssayWords = 300;
  const essayProgress = isEssay ? Math.min(100, Math.round((words / minEssayWords) * 100)) : 0;

  const handleSaveDraft = async () => {
    if (!isAuthenticated) {
      setSaveMessage('Đã lưu nháp cục bộ (hãy đăng nhập để đồng bộ máy chủ).');
      return;
    }
    setSaving(true);
    setSaveError('');
    setSaveMessage('');
    try {
      const res = await examApi.saveWritingDraft({
        examId,
        questionId: question.id,
        attemptKey,
        responseText: value,
      });
      setSaveMessage(`Đã lưu nháp máy chủ (${res.wordCount ?? words} từ).`);
    } catch (err) {
      setSaveError(err?.message || 'Không thể lưu nháp bài viết.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-amber-200 bg-amber-50/80 px-4 py-2.5 text-xs">
        <div className="inline-flex items-center gap-1.5 font-bold text-amber-900">
          <PenTool className="h-4 w-4 text-[#d97706]" />
          <span>
            Câu {taskNo} ·{' '}
            {taskNo <= 5
              ? 'Viết 1 câu hoàn chỉnh theo tranh & 2 từ khóa'
              : taskNo <= 7
                ? 'Phản hồi email yêu cầu công việc'
                : 'Viết bài luận nêu quan điểm'}
          </span>
        </div>
        {question.swTime && (
          <span className="inline-flex items-center gap-1 font-semibold text-amber-800">
            <Clock className="h-3.5 w-3.5" /> {question.swTime}
          </span>
        )}
      </div>

      {keywords.length > 0 && (
        <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
          <div className="mb-2 text-xs font-bold text-[#111936]">
            Từ / cụm từ bắt buộc phải có trong câu (có thể chia thì/dạng từ):
          </div>
          <div className="flex flex-wrap gap-2">
            {keywords.map((kw, idx) => {
              const matched = checkKeywordUsed(value, kw);
              return (
                <span
                  key={idx}
                  className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-bold transition ${
                    matched
                      ? 'border-emerald-300 bg-emerald-50 text-emerald-700'
                      : 'border-amber-300 bg-amber-50 text-amber-900'
                  }`}
                >
                  {matched && <Check className="h-3.5 w-3.5" />}
                  {kw}
                </span>
              );
            })}
          </div>
        </div>
      )}

      {isEssay && (
        <div className="rounded-xl border border-indigo-100 bg-indigo-50/70 p-3.5 text-xs">
          <div className="flex items-center justify-between font-bold text-[#1e3a8a]">
            <span>Khuyến nghị bài luận hiệu quả: từ {minEssayWords} từ trở lên</span>
            <span className="tabular-nums">{words} / {minEssayWords} từ ({essayProgress}%)</span>
          </div>
          <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-indigo-100">
            <div
              className={`h-full rounded-full transition-all ${
                words >= minEssayWords ? 'bg-emerald-500' : 'bg-[#3e63dd]'
              }`}
              style={{ width: `${essayProgress}%` }}
            />
          </div>
        </div>
      )}

      <div>
        <div className="mb-2 flex items-center justify-between text-xs">
          <span className="font-semibold text-[#5c6580]">Bài làm của bạn</span>
          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-bold text-[#111936] tabular-nums">
            Số từ: {words}
          </span>
        </div>
        <textarea
          rows={taskNo <= 5 ? 4 : taskNo <= 7 ? 9 : 14}
          value={value}
          onChange={(e) => {
            setSaveMessage('');
            onChangeText(question.id, e.target.value);
          }}
          placeholder={
            taskNo <= 5
              ? 'Viết một câu tiếng Anh hoàn chỉnh mô tả bức tranh và sử dụng cả 2 từ khóa trên...'
              : taskNo <= 7
                ? 'Dear ...,\n\nViết email phản hồi đầy đủ các yêu cầu trong đề bài...'
                : 'Viết bài luận nêu rõ quan điểm, lý do và ví dụ minh họa (khuyến nghị tối thiểu 300 từ)...'
          }
          className="w-full rounded-lg border border-slate-300 bg-white p-4 text-sm leading-relaxed text-[#111936] focus:border-[#16204f] focus:outline-none focus:ring-2 focus:ring-[#16204f]/15"
        />
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2">
        <button
          type="button"
          onClick={handleSaveDraft}
          disabled={saving}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-[#111936] hover:bg-slate-50 disabled:opacity-50"
        >
          <Save className="h-3.5 w-3.5 text-[#16204f]" />
          {saving ? 'Đang lưu nháp...' : 'Lưu nháp bài viết'}
        </button>

        {saveMessage && <span className="text-xs font-medium text-emerald-700">{saveMessage}</span>}
        {saveError && (
          <span className="inline-flex items-center gap-1 text-xs font-medium text-rose-600">
            <AlertCircle className="h-3.5 w-3.5" /> {saveError}
          </span>
        )}
      </div>
    </div>
  );
}
