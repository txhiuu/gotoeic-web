import { useEffect, useRef, useState } from 'react';
import { Mic, Square, Play, RotateCcw, CheckCircle2, AlertCircle, Clock, UploadCloud } from 'lucide-react';
import { examApi } from '../../api';
import { formatTimerClock } from '../../utils/format';
import AudioExamPlayer from './AudioExamPlayer';

function getSpeakingDefaults(question) {
  const taskNo = Number(question.taskNumber) || 1;
  if (taskNo <= 2) return { prep: question.prepSeconds || 45, resp: question.responseSeconds || 45, title: 'Read a text aloud (Đọc to đoạn văn)' };
  if (taskNo <= 4) return { prep: question.prepSeconds || 45, resp: question.responseSeconds || 30, title: 'Describe a picture (Mô tả tranh)' };
  if (taskNo <= 6) return { prep: question.prepSeconds || 3, resp: question.responseSeconds || 15, title: 'Respond to questions (Trả lời câu hỏi)' };
  if (taskNo === 7) return { prep: question.prepSeconds || 3, resp: question.responseSeconds || 30, title: 'Respond to questions (Trả lời câu hỏi)' };
  if (taskNo <= 9) return { prep: question.prepSeconds || 3, resp: question.responseSeconds || 15, title: 'Respond using information provided' };
  if (taskNo === 10) return { prep: question.prepSeconds || 3, resp: question.responseSeconds || 30, title: 'Respond using info (Câu 10 phát 2 lần)' };
  return { prep: question.prepSeconds || 45, resp: question.responseSeconds || 60, title: 'Express an opinion (Nêu quan điểm)' };
}

export default function SpeakingTaskPanel({
  question,
  examId,
  attemptKey,
  savedRecording,
  isAuthenticated,
  isTimedFullTest = true,
  promptPlayCount = 0,
  onPromptPlayCompleted,
  onRecordingSaved,
}) {
  const defaults = getSpeakingDefaults(question);
  const prepTotal = Number(question.prepSeconds ?? defaults.prep);
  const respTotal = Number(question.responseSeconds ?? defaults.resp);
  const playLimit = Number(question.playLimit ?? (Number(question.taskNumber) === 10 ? 2 : 1));

  // 'idle' | 'prep' | 'recording' | 'uploading' | 'done'
  const [phase, setPhase] = useState(savedRecording?.audioUrl ? 'done' : 'idle');
  const [phaseSeconds, setPhaseSeconds] = useState(prepTotal);
  const [micError, setMicError] = useState('');
  const [uploadStatus, setUploadStatus] = useState(savedRecording?.audioUrl ? 'uploaded' : '');
  const [localUrl, setLocalUrl] = useState(savedRecording?.localUrl || savedRecording?.audioUrl || '');

  const recorderRef = useRef(null);
  const streamRef = useRef(null);
  const chunksRef = useRef([]);
  const recordStartedAtRef = useRef(0);
  const intervalRef = useRef(null);

  const stopStreamTracks = () => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
  };

  useEffect(() => {
    setPhase(savedRecording?.audioUrl ? 'done' : 'idle');
    setPhaseSeconds(prepTotal);
    setMicError('');
    setUploadStatus(savedRecording?.audioUrl ? 'uploaded' : '');
    setLocalUrl(savedRecording?.localUrl || savedRecording?.audioUrl || '');
    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current);
      if (recorderRef.current && recorderRef.current.state === 'recording') {
        try {
          recorderRef.current.stop();
        } catch {
          // ignore
        }
      }
      stopStreamTracks();
    };
  }, [question.id, prepTotal]);

  useEffect(() => {
    if (intervalRef.current) clearInterval(intervalRef.current);
    if (phase !== 'prep' && phase !== 'recording') return;

    intervalRef.current = setInterval(() => {
      setPhaseSeconds((prev) => {
        if (prev <= 1) {
          clearInterval(intervalRef.current);
          if (phase === 'prep') {
            beginRecording();
          } else if (phase === 'recording') {
            stopRecording();
          }
          return 0;
        }
        return prev - 1;
      });
    }, 1000);

    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current);
    };
  }, [phase]);

  const startPreparation = () => {
    setMicError('');
    setPhaseSeconds(prepTotal);
    setPhase('prep');
  };

  const beginRecording = async () => {
    setMicError('');
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setMicError('Trình duyệt hiện tại không hỗ trợ thu âm micro (MediaRecorder).');
      setPhase('idle');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      chunksRef.current = [];

      const mimeCandidates = ['audio/webm;codecs=opus', 'audio/webm', 'audio/ogg;codecs=opus', 'audio/mp4'];
      const chosenMime = mimeCandidates.find((m) => MediaRecorder.isTypeSupported(m)) || '';
      const recorder = chosenMime ? new MediaRecorder(stream, { mimeType: chosenMime }) : new MediaRecorder(stream);
      recorderRef.current = recorder;

      recorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) chunksRef.current.push(ev.data);
      };

      recorder.onstop = async () => {
        stopStreamTracks();
        const blobType = recorder.mimeType || 'audio/webm';
        const blob = new Blob(chunksRef.current, { type: blobType });
        const durationSec = Math.max(1, Math.round((Date.now() - recordStartedAtRef.current) / 1000));
        const objectUrl = URL.createObjectURL(blob);
        setLocalUrl(objectUrl);

        if (!isAuthenticated) {
          setPhase('done');
          setUploadStatus('local_only');
          onRecordingSaved?.(question.id, {
            localUrl: objectUrl,
            audioUrl: '',
            durationSeconds: durationSec,
            uploaded: false,
          });
          return;
        }

        setPhase('uploading');
        setUploadStatus('uploading');
        try {
          const ext = blobType.includes('ogg') ? 'ogg' : blobType.includes('mp4') ? 'm4a' : 'webm';
          const fd = new FormData();
          fd.append('file', blob, `speaking_q${question.id}.${ext}`);
          fd.append('examId', String(examId));
          fd.append('questionId', String(question.id));
          fd.append('attemptKey', attemptKey);
          fd.append('durationSeconds', String(durationSec));
          const res = await examApi.uploadSpeakingRecording(fd);
          setPhase('done');
          setUploadStatus('uploaded');
          onRecordingSaved?.(question.id, {
            localUrl: objectUrl,
            audioUrl: res.audioUrl,
            durationSeconds: res.durationSeconds ?? durationSec,
            uploaded: true,
          });
        } catch (err) {
          setPhase('done');
          setUploadStatus('error');
          setMicError(err?.message || 'Lỗi tải bản ghi lên máy chủ.');
        }
      };

      recordStartedAtRef.current = Date.now();
      recorder.start(250);
      setPhaseSeconds(respTotal);
      setPhase('recording');
    } catch {
      stopStreamTracks();
      setPhase('idle');
      setMicError('Không thể truy cập micro. Vui lòng cấp quyền Microphone trong thanh địa chỉ trình duyệt rồi bấm Thử lại.');
    }
  };

  const stopRecording = () => {
    if (intervalRef.current) clearInterval(intervalRef.current);
    if (recorderRef.current && recorderRef.current.state === 'recording') {
      recorderRef.current.stop();
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-rose-200 bg-rose-50/70 px-4 py-2.5 text-xs">
        <div className="font-bold text-[#be123c]">
          Câu {question.taskNumber || ''} · {defaults.title}
        </div>
        <div className="inline-flex items-center gap-3 font-semibold text-rose-800">
          <span className="inline-flex items-center gap-1">
            <Clock className="h-3.5 w-3.5" /> Chuẩn bị: {prepTotal}s
          </span>
          <span>Trả lời: {respTotal}s</span>
        </div>
      </div>

      {Number(question.taskNumber) === 8 && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2 text-xs text-amber-900">
          Mẹo chuẩn ETS: Bạn có 45 giây đọc bảng thông tin phía trên trước khi trả lời các câu 8–10. Câu 10 được nghe câu hỏi tối đa 2 lần.
        </div>
      )}

      {question.audioUrl && (
        <AudioExamPlayer
          src={question.audioUrl}
          title={
            Number(question.taskNumber) === 10
              ? 'Audio câu hỏi Speaking 10 (phát tối đa 2 lần)'
              : `Audio câu hỏi Speaking ${question.taskNumber || ''}`
          }
          lockReplay={isTimedFullTest}
          allowFreeControls={!isTimedFullTest}
          playLimit={playLimit}
          playCount={promptPlayCount}
          onPlayCompleted={() => onPromptPlayCompleted?.(question.id)}
        />
      )}

      <div className="rounded-xl border border-slate-200 bg-slate-50/80 p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="text-sm font-bold text-[#111936]">Trình thu âm bài nói</div>
            <p className="text-xs text-[#5c6580]">
              Cấp quyền micro để ghi âm, nghe lại và lưu bài nói.
            </p>
          </div>
          <div className="text-right tabular-nums">
            {phase === 'prep' && (
              <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-900">
                <Clock className="h-3.5 w-3.5 animate-pulse" />
                Chuẩn bị: {formatTimerClock(phaseSeconds)}
              </span>
            )}
            {phase === 'recording' && (
              <span className="inline-flex items-center gap-1.5 rounded-full bg-rose-600 px-3 py-1 text-xs font-bold text-white">
                <span className="h-2 w-2 rounded-full bg-white animate-ping" />
                Đang ghi âm: {formatTimerClock(phaseSeconds)}
              </span>
            )}
            {phase === 'uploading' && (
              <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-100 px-3 py-1 text-xs font-bold text-[#3e63dd]">
                <UploadCloud className="h-3.5 w-3.5 animate-bounce" />
                Đang lưu bản ghi...
              </span>
            )}
          </div>
        </div>

        <div className="mt-4 flex flex-wrap gap-2.5">
          {phase === 'idle' && (
            <>
              <button
                type="button"
                onClick={startPreparation}
                className="inline-flex items-center gap-1.5 rounded-lg bg-amber-500 px-4 py-2 text-xs font-bold text-white hover:bg-amber-600"
              >
                <Clock className="h-3.5 w-3.5" /> Bắt đầu chuẩn bị ({prepTotal}s)
              </button>
              <button
                type="button"
                onClick={beginRecording}
                className="inline-flex items-center gap-1.5 rounded-lg bg-[#e5484d] px-4 py-2 text-xs font-bold text-white hover:bg-rose-700"
              >
                <Mic className="h-3.5 w-3.5" /> Ghi âm ngay ({respTotal}s)
              </button>
            </>
          )}

          {phase === 'prep' && (
            <button
              type="button"
              onClick={beginRecording}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[#e5484d] px-4 py-2 text-xs font-bold text-white hover:bg-rose-700"
            >
              <Play className="h-3.5 w-3.5" /> Bỏ qua chuẩn bị & Thu âm ngay
            </button>
          )}

          {phase === 'recording' && (
            <button
              type="button"
              onClick={stopRecording}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-4 py-2 text-xs font-bold text-white hover:bg-slate-800"
            >
              <Square className="h-3.5 w-3.5" /> Dừng ghi âm
            </button>
          )}

          {phase === 'done' && (
            <button
              type="button"
              onClick={beginRecording}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-bold text-[#111936] hover:bg-slate-100"
            >
              <RotateCcw className="h-3.5 w-3.5" /> Ghi âm lại
            </button>
          )}
        </div>

        {micError && (
          <div className="mt-3 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <div>{micError}</div>
          </div>
        )}

        {localUrl && (
          <div className="mt-4 space-y-2 rounded-xl border border-slate-200 bg-white p-3">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-bold text-[#111936]">Nghe lại bản ghi của bạn</span>
              {uploadStatus === 'uploaded' && (
                <span className="inline-flex items-center gap-1 font-semibold text-emerald-700">
                  <CheckCircle2 className="h-3.5 w-3.5" /> Đã lưu bản ghi
                </span>
              )}
              {uploadStatus === 'local_only' && (
                <span className="font-semibold text-amber-700">
                  Lưu tạm trên trình duyệt (đăng nhập để lưu lâu dài)
                </span>
              )}
            </div>
            <audio controls src={localUrl} className="w-full" />
          </div>
        )}
      </div>
    </div>
  );
}
