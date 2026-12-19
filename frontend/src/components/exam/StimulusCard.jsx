import { FileText, Headphones, Table2, Languages } from 'lucide-react';
import AudioExamPlayer from './AudioExamPlayer';

function renderTextWithBlanks(text) {
  if (!text) return null;
  const parts = String(text).split(/(\[\d+\])/g);
  return parts.map((chunk, idx) =>
    /^\[\d+\]$/.test(chunk) ? (
      <span
        key={idx}
        className="mx-0.5 inline-flex items-center rounded-md bg-indigo-100 px-1.5 py-0.5 font-bold text-[#3e63dd]"
      >
        {chunk}
      </span>
    ) : (
      <span key={idx}>{chunk}</span>
    )
  );
}

export default function StimulusCard({
  stimulus,
  showTranslation = false,
  showTranscript = false,
  lockAudioReplay = false,
  audioPlayCount = 0,
  onAudioStarted,
  onAudioEnded,
}) {
  if (!stimulus) return null;

  const docs = Array.isArray(stimulus.documents) ? stimulus.documents : [];
  const isAudioStimulus = Boolean(stimulus.audioUrl);
  const isSchedule = stimulus.stimulusType === 'SCHEDULE_INFO' || stimulus.stimulusType === 'INFORMATION_CARD';

  return (
    <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50/80 p-4 sm:p-5">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200/80 pb-2.5">
        <div className="flex items-center gap-2 text-sm font-bold text-[#111936]">
          {isAudioStimulus ? (
            <Headphones className="h-4 w-4 text-[#0e9384]" />
          ) : isSchedule ? (
            <Table2 className="h-4 w-4 text-[#e5484d]" />
          ) : (
            <FileText className="h-4 w-4 text-[#3e63dd]" />
          )}
          <span>{stimulus.title || 'Ngữ cảnh câu hỏi'}</span>
        </div>
        {docs.length > 1 && (
          <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-[11px] font-bold text-[#3e63dd]">
            Đọc hiểu {docs.length} văn bản liên kết
          </span>
        )}
      </div>

      {stimulus.audioUrl && (
        <AudioExamPlayer
          src={stimulus.audioUrl}
          title={stimulus.title || 'Audio đoạn hội thoại / bài nói'}
          lockReplay={lockAudioReplay}
          allowFreeControls={showTranscript || !lockAudioReplay}
          playLimit={1}
          playCount={audioPlayCount}
          onPlayStarted={onAudioStarted}
          onPlayCompleted={onAudioEnded}
        />
      )}

      {stimulus.imageUrl && (
        <img
          src={stimulus.imageUrl}
          alt={stimulus.title || 'Stimulus graphic'}
          className="max-h-72 w-auto rounded-xl border border-slate-200 bg-white object-contain"
        />
      )}

      {docs.length > 0 ? (
        <div className="space-y-3">
          {docs.map((doc, idx) => (
            <div key={idx} className="rounded-lg border border-slate-200 bg-white p-4">
              <div className="mb-2 flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-2">
                <span className="text-xs font-bold uppercase tracking-wide text-[#3e63dd]">
                  {doc.docType || `Văn bản ${idx + 1}`} {doc.title ? `· ${doc.title}` : ''}
                </span>
              </div>
              <div className="whitespace-pre-line font-sans text-sm leading-relaxed text-[#111936]">
                {renderTextWithBlanks(doc.body || doc.content || '')}
              </div>
              {showTranslation && doc.translationVi && (
                <div className="mt-3 rounded-lg border border-blue-100 bg-blue-50/70 p-3 text-xs leading-relaxed text-slate-700">
                  <div className="mb-1 flex items-center gap-1 font-bold text-[#1d4ed8]">
                    <Languages className="h-3.5 w-3.5" /> Bản dịch tiếng Việt
                  </div>
                  <div className="whitespace-pre-line">{doc.translationVi}</div>
                </div>
              )}
            </div>
          ))}
        </div>
      ) : (
        stimulus.contentText && (
          <div className="rounded-lg border border-slate-200 bg-white p-4 text-sm leading-relaxed text-[#111936] whitespace-pre-line">
            {renderTextWithBlanks(stimulus.contentText)}
          </div>
        )
      )}

      {showTranslation && docs.length === 0 && stimulus.translationVi && (
        <div className="rounded-xl border border-blue-100 bg-blue-50/70 p-3.5 text-xs leading-relaxed text-slate-700">
          <div className="mb-1 flex items-center gap-1 font-bold text-[#1d4ed8]">
            <Languages className="h-3.5 w-3.5" /> Bản dịch tiếng Việt ngữ cảnh
          </div>
          <div className="whitespace-pre-line">{stimulus.translationVi}</div>
        </div>
      )}

      {showTranscript && (stimulus.transcriptEn || stimulus.transcriptVi) && (
        <div className="grid gap-3 pt-1 md:grid-cols-2">
          {stimulus.transcriptEn && (
            <div className="rounded-xl border border-slate-200 bg-white p-3.5 text-xs leading-relaxed text-slate-700">
              <div className="mb-1 font-bold text-[#0e9384]">Transcript (Tiếng Anh)</div>
              <div className="whitespace-pre-line">{stimulus.transcriptEn}</div>
            </div>
          )}
          {stimulus.transcriptVi && (
            <div className="rounded-xl border border-blue-100 bg-blue-50/70 p-3.5 text-xs leading-relaxed text-slate-700">
              <div className="mb-1 font-bold text-[#1d4ed8]">Bản dịch hội thoại (Tiếng Việt)</div>
              <div className="whitespace-pre-line">{stimulus.transcriptVi}</div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
