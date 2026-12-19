export function isSWPart(part) {
  return part === 'Speaking' || part === 'Writing';
}

export function extractSWMeta(question) {
  const readPrefix = (val, prefix) =>
    typeof val === 'string' && val.startsWith(prefix) ? val.slice(prefix.length).trim() : '';

  return {
    sample: readPrefix(question?.optionA, 'Sample:'),
    timeNote: readPrefix(question?.optionB, 'Time:'),
    requirements: readPrefix(question?.optionC, 'Requirements:'),
  };
}

export function normalizeExamQuestion(row) {
  const part = String(row.part || 'Part 5');
  const lower = part.toLowerCase();
  const isSW = lower.includes('speaking') || lower.includes('writing');
  const type = lower.includes('speaking') ? 'speaking' : lower.includes('writing') ? 'writing' : 'mcq';

  const opts = ['A', 'B', 'C', 'D']
    .map((letter) => row[`option${letter}`] ?? row[`option_${letter.toLowerCase()}`] ?? null)
    .filter((val) => val !== null && String(val).trim() !== '');

  const meta = extractSWMeta(row);

  const parsedDetail =
    row.explanationDetail && typeof row.explanationDetail === 'object'
      ? row.explanationDetail
      : null;

  const parsedRubric =
    row.rubric && typeof row.rubric === 'object'
      ? row.rubric
      : typeof row.rubric === 'string' && row.rubric.trim().startsWith('{')
        ? (() => {
            try {
              return JSON.parse(row.rubric);
            } catch {
              return null;
            }
          })()
        : null;

  return {
    id: Number(row.id),
    examId: Number(row.examId ?? row.exam_id),
    questionCode: row.questionCode || row.question_code || '',
    part,
    partId: row.partId ?? row.part_id ?? null,
    questionType: row.questionType ?? row.question_type ?? (isSW ? type.toUpperCase() : 'MCQ'),
    type,
    isSW,
    content: row.content || '',
    passageText: row.passageText || row.passage_text || '',
    documents: Array.isArray(row.documents) ? row.documents : [],
    stimulusId: row.stimulusId ?? row.stimulus_id ?? null,
    stimulusOrder: row.stimulusOrder ?? row.stimulus_order ?? null,
    stimulusTitle: row.stimulusTitle || '',
    stimulusType: row.stimulusType || '',
    taskNumber: row.taskNumber ?? row.task_number ?? null,
    prepSeconds: row.prepSeconds ?? row.prep_seconds ?? null,
    responseSeconds: row.responseSeconds ?? row.response_seconds ?? null,
    playLimit: row.playLimit ?? row.play_limit ?? null,
    hideOptionsDuringTest: Boolean(row.hideOptionsDuringTest ?? row.hide_options_during_test),
    hideContentDuringTest: Boolean(row.hideContentDuringTest ?? row.hide_content_during_test),
    opts,
    explanation: row.explanation || '',
    explanationDetail: parsedDetail,
    transcriptEn: row.transcriptEn || row.transcript_en || '',
    transcriptVi: row.transcriptVi || row.transcript_vi || '',
    translationVi: row.translationVi || row.translation_vi || '',
    audioUrl: row.audioUrl || row.audio_url || '',
    imageUrl: row.imageUrl || row.image_url || '',
    swSample: row.sampleAnswer || row.sample_answer || meta.sample,
    swTime: row.timeNote || row.time_note || meta.timeNote,
    swRequirements: row.keywords || meta.requirements,
    rubric: parsedRubric || (typeof row.rubric === 'string' ? row.rubric : null),
    correctAnswer: row.correctAnswer || null,
  };
}

export function countWords(text) {
  const clean = String(text || '').trim();
  if (!clean) return 0;
  return clean.split(/\s+/).length;
}

export function formatDate(value) {
  if (!value) return '—';
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? String(value) : d.toLocaleDateString('vi-VN');
}

export function formatDateTime(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return String(iso);
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function formatTimerClock(totalSeconds) {
  const safe = Math.max(0, Number(totalSeconds) || 0);
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export function computeToeicScoreFromRatio(totalCorrect, totalQuestions) {
  const total = Number(totalQuestions) || 0;
  const correct = Number(totalCorrect) || 0;
  if (total <= 0) return 0;
  return Math.min(990, Math.round((correct / total) * 990));
}
