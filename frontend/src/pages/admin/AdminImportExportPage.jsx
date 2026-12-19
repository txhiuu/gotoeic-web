import { useCallback, useEffect, useRef, useState } from 'react';
import {
  FileSpreadsheet,
  Upload,
  Download,
  CheckCircle2,
  AlertTriangle,
  XCircle,
  Loader2,
  FileDown,
  Database,
  Layers,
  BarChart3,
  RefreshCw,
} from 'lucide-react';
import { categoryAdminApi, importExportApi } from '../../api';
import { useToast } from '../../contexts/ToastContext';
import { EmptyState, ErrorState, LoadingState } from '../../components/common/StatusStates';
import ConfirmModal from '../../components/common/ConfirmModal';

const PRESET_OPTIONS = [
  { value: '7D', label: '7 ngày gần nhất' },
  { value: '30D', label: '30 ngày gần nhất' },
  { value: '90D', label: '90 ngày gần nhất' },
  { value: 'YEAR', label: '1 năm qua' },
  { value: 'ALL', label: 'Toàn thời gian' },
  { value: 'CUSTOM', label: 'Tùy chọn khoảng ngày' },
];

const SKILL_OPTIONS = ['ALL', 'LISTENING', 'READING', 'SPEAKING', 'WRITING'];

function StatusBadge({ status }) {
  if (status === 'VALID') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-[11px] font-bold text-emerald-700 border border-emerald-200">
        <CheckCircle2 className="h-3 w-3" /> Hợp lệ
      </span>
    );
  }
  if (status === 'SKIPPED') {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-bold text-amber-800 border border-amber-200">
        <AlertTriangle className="h-3 w-3" /> Bỏ qua
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2.5 py-0.5 text-[11px] font-bold text-rose-700 border border-rose-200">
      <XCircle className="h-3 w-3" /> Lỗi
    </span>
  );
}

export default function AdminImportExportPage() {
  const { showToast } = useToast();
  const [activeTab, setActiveTab] = useState('import'); // 'import' | 'export'

  // ---- Import state ----
  const fileInputRef = useRef(null);
  const [selectedFile, setSelectedFile] = useState(null);
  const [duplicatePolicy, setDuplicatePolicy] = useState('REJECT');
  const [validating, setValidating] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [confirmError, setConfirmError] = useState('');
  const [downloadingTemplate, setDownloadingTemplate] = useState(false);

  const [fatalError, setFatalError] = useState('');
  const [fatalErrors, setFatalErrors] = useState([]);
  const [validation, setValidation] = useState(null);
  const [importResult, setImportResult] = useState(null);

  // ---- Export filter metadata ----
  const [metaLoading, setMetaLoading] = useState(false);
  const [metaError, setMetaError] = useState('');
  const [parts, setParts] = useState([]);
  const [topics, setTopics] = useState([]);
  const [levels, setLevels] = useState([]);
  const [downloadingKey, setDownloadingKey] = useState('');

  const [qFilter, setQFilter] = useState({
    search: '',
    skill: 'ALL',
    part: '',
    topicId: '',
    levelId: '',
    questionType: 'ALL',
  });
  const [eFilter, setEFilter] = useState({
    search: '',
    isPublic: '',
    skill: 'ALL',
  });
  const [aFilter, setAFilter] = useState({
    preset: 'ALL',
    startDate: '',
    endDate: '',
    skill: 'ALL',
  });

  const loadCategories = useCallback(async () => {
    setMetaLoading(true);
    setMetaError('');
    try {
      const [pRes, tRes, lRes] = await Promise.all([
        categoryAdminApi.listParts(),
        categoryAdminApi.listTopics(''),
        categoryAdminApi.listLevels(),
      ]);
      setParts(pRes.items || []);
      setTopics(tRes.items || []);
      setLevels(lRes.items || []);
    } catch (err) {
      setMetaError(err.message || 'Không tải được danh mục lọc Export.');
    } finally {
      setMetaLoading(false);
    }
  }, []);

  useEffect(() => {
    if (activeTab === 'export' && parts.length === 0 && !metaLoading) {
      loadCategories();
    }
  }, [activeTab, parts.length, metaLoading, loadCategories]);

  // ---- Handlers: Import ----
  const handleDownloadTemplate = async () => {
    setDownloadingTemplate(true);
    try {
      const filename = await importExportApi.downloadTemplate();
      showToast(`Đã tải template mẫu: ${filename}`, 'success');
    } catch (err) {
      showToast(err.message || 'Không thể tải template Excel.', 'error');
    } finally {
      setDownloadingTemplate(false);
    }
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0] || null;
    setSelectedFile(file);
    setValidation(null);
    setFatalError('');
    setFatalErrors([]);
    setImportResult(null);
  };

  const handleValidate = async () => {
    if (!selectedFile) {
      showToast('Vui lòng chọn tệp Excel (.xlsx) trước khi kiểm tra.', 'warning');
      return;
    }
    setValidating(true);
    setFatalError('');
    setFatalErrors([]);
    setValidation(null);
    setImportResult(null);
    try {
      const res = await importExportApi.validateImport(selectedFile, duplicatePolicy);
      setValidation(res);
      if (res.canConfirm) {
        showToast(`Kiểm tra hợp lệ ${res.validCount} câu hỏi, sẵn sàng xác nhận import.`, 'success');
      } else {
        showToast('Phát hiện lỗi hoặc không có câu hỏi hợp lệ để import. Xem chi tiết bên dưới.', 'warning');
      }
    } catch (err) {
      setFatalError(err.message || 'Tệp Excel không hợp lệ.');
      setFatalErrors(Array.isArray(err.data?.errors) ? err.data.errors : []);
      showToast(err.message || 'Kiểm tra file Excel thất bại.', 'error');
    } finally {
      setValidating(false);
    }
  };

  const handleConfirmImport = async () => {
    if (!validation?.batchToken) return;
    setConfirming(true);
    setConfirmError('');
    try {
      const res = await importExportApi.confirmImport(validation.batchToken, duplicatePolicy);
      setImportResult(res);
      setValidation(null);
      setSelectedFile(null);
      if (fileInputRef.current) fileInputRef.current.value = '';
      setConfirmOpen(false);
      showToast(res.message || 'Import câu hỏi thành công!', 'success');
    } catch (err) {
      const msg = err.message || 'Xác nhận import thất bại.';
      setConfirmError(msg);
      showToast(msg, 'error');
    } finally {
      setConfirming(false);
    }
  };

  // ---- Handlers: Export ----
  const handleExport = async (key, fn) => {
    if (key.startsWith('analytics_') && aFilter.preset === 'CUSTOM' && (!aFilter.startDate || !aFilter.endDate)) {
      showToast('Vui lòng chọn đủ Từ ngày và Đến ngày cho khoảng tùy chọn.', 'warning');
      return;
    }
    setDownloadingKey(key);
    try {
      const filename = await fn();
      showToast(`Đã tải xuống ${filename}`, 'success');
    } catch (err) {
      showToast(err.message || 'Không thể xuất file báo cáo.', 'error');
    } finally {
      setDownloadingKey('');
    }
  };

  const filteredParts = qFilter.skill === 'ALL' ? parts : parts.filter((p) => p.skill === qFilter.skill);
  const previewRows = validation?.previewRows || [];
  const rowErrors = validation?.errors || [];
  const stimulusPreviews = validation?.stimulusPreviews || [];

  return (
    <div className="space-y-6">
      {/* Header & Tabs */}
      <div className="flex flex-col gap-4 rounded-xl border border-slate-200 bg-white p-5 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-xl font-bold text-[#111936]">Nhập / Xuất Dữ liệu Excel &amp; CSV</h1>
          <p className="mt-1 text-sm text-[#5c6580]">
            Nhập hàng loạt câu hỏi 4 kỹ năng qua bước kiểm tra xem trước hoặc xuất dữ liệu ngân hàng đề và thống kê.
          </p>
        </div>

        <div className="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1">
          <button
            type="button"
            onClick={() => setActiveTab('import')}
            className={`inline-flex items-center gap-2 rounded-md px-4 py-2 text-sm font-semibold transition ${
              activeTab === 'import' ? 'bg-white text-[#16204f]' : 'text-[#5c6580] hover:text-[#111936]'
            }`}
          >
            <Upload className="h-4 w-4" /> Import Excel (.xlsx)
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('export')}
            className={`inline-flex items-center gap-2 rounded-md px-4 py-2 text-sm font-semibold transition ${
              activeTab === 'export' ? 'bg-white text-[#16204f]' : 'text-[#5c6580] hover:text-[#111936]'
            }`}
          >
            <Download className="h-4 w-4" /> Export (.xlsx / .csv)
          </button>
        </div>
      </div>

      {/* ==================== TAB 1: IMPORT ==================== */}
      {activeTab === 'import' && (
        <div className="space-y-6">
          {/* Success result banner */}
          {importResult && (
            <div className="rounded-xl border border-emerald-200 bg-emerald-50/90 p-5">
              <div className="flex items-start gap-3">
                <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0 text-emerald-600" />
                <div>
                  <h2 className="text-base font-bold text-emerald-950">{importResult.message}</h2>
                  <p className="mt-1 text-sm text-emerald-800">
                    Đã lưu <strong>{importResult.importedQuestions}</strong> câu hỏi và{' '}
                    <strong>{importResult.importedStimuli}</strong> Stimulus mới.{' '}
                    {importResult.skippedCount > 0 && `Bỏ qua ${importResult.skippedCount} câu trùng mã.`}
                  </p>
                </div>
              </div>
            </div>
          )}

          {/* Step 1 & Step 2 Grid */}
          <div className="grid grid-cols-1 gap-5 lg:grid-cols-3">
            {/* Template Download */}
            <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
              <div>
                <div className="flex items-center gap-2.5 text-[#16204f]">
                  <FileSpreadsheet className="h-5 w-5" />
                  <h2 className="text-base font-bold">Bước 1: Tải file mẫu chuẩn</h2>
                </div>
                <p className="mt-2 text-xs leading-relaxed text-[#5c6580]">
                  Workbook mẫu gồm 4 sheet: <code>Instructions</code>, <code>Questions</code> (3 ví dụ mẫu Part 5, Part 2 &amp; Speaking),{' '}
                  <code>Stimuli</code> và <code>References</code> (danh sách Part, Chủ đề, Mức độ hiện có).
                </p>
                <ul className="mt-3 space-y-1 text-xs text-[#5c6580]">
                  <li>• Giới hạn: định dạng <code>.xlsx</code>, tối đa 5MB, tối đa 1.000 dòng/sheet.</li>
                  <li>• Không dùng mã tiền tố <code>MT01_</code> thuộc bộ đề Mock Test 01.</li>
                </ul>
              </div>
              <button
                type="button"
                disabled={downloadingTemplate}
                onClick={handleDownloadTemplate}
                className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-lg border border-[#16204f] bg-white px-4 py-2.5 text-sm font-semibold text-[#16204f] transition hover:bg-slate-50 disabled:opacity-60"
              >
                {downloadingTemplate ? <Loader2 className="h-4 w-4 animate-spin" /> : <FileDown className="h-4 w-4" />}
                {downloadingTemplate ? 'Đang tạo template...' : 'Tải Excel Template (.xlsx)'}
              </button>
            </div>

            {/* Upload & Validate Form */}
            <div className="rounded-xl border border-slate-200 bg-white p-5 lg:col-span-2">
              <div className="flex items-center gap-2.5 text-[#16204f]">
                <Upload className="h-5 w-5" />
                <h2 className="text-base font-bold">Bước 2: Chọn tệp Excel &amp; Kiểm tra (Preview)</h2>
              </div>
              <p className="mt-1 text-xs text-[#5c6580]">
                Kiểm tra định dạng, cấu trúc cột và đối chiếu Part, Topic, Level, Stimulus, Media trước khi xác nhận lưu.
              </p>

              <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div>
                  <label className="mb-1.5 block text-xs font-semibold text-[#111936]">
                    Chọn file Excel (.xlsx) *
                  </label>
                  <input
                    ref={fileInputRef}
                    type="file"
                    accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    onChange={handleFileChange}
                    className="block w-full rounded-lg border border-slate-200 bg-slate-50 px-3 py-2 text-xs text-[#111936] file:mr-3 file:rounded-md file:border-0 file:bg-[#16204f] file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-white hover:file:bg-[#0f1738]"
                  />
                  {selectedFile && (
                    <p className="mt-1.5 text-xs text-emerald-700 font-medium truncate">
                      Đã chọn: {selectedFile.name} ({(selectedFile.size / 1024).toFixed(1)} KB)
                    </p>
                  )}
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-semibold text-[#111936]">
                    Xử lý nếu trùng mã câu hỏi
                  </label>
                  <select
                    value={duplicatePolicy}
                    onChange={(e) => {
                      setDuplicatePolicy(e.target.value);
                      setValidation(null);
                    }}
                    className="w-full rounded-lg border border-slate-200 bg-white px-3 py-2.5 text-sm text-[#111936] focus:border-[#16204f] focus:outline-none"
                  >
                    <option value="REJECT">Báo lỗi &amp; chặn import nếu trùng mã (REJECT)</option>
                    <option value="SKIP">Bỏ qua câu trùng mã, chỉ nhập câu mới (SKIP)</option>
                  </select>
                </div>
              </div>

              <div className="mt-5 flex flex-wrap items-center justify-end gap-3">
                <button
                  type="button"
                  disabled={!selectedFile || validating}
                  onClick={handleValidate}
                  className="inline-flex items-center gap-2 rounded-lg bg-[#16204f] px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-[#0f1738] disabled:opacity-50"
                >
                  {validating ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
                  {validating ? 'Đang kiểm tra...' : 'Kiểm tra & Xem trước'}
                </button>
              </div>
            </div>
          </div>

          {/* Fatal structural errors (HTTP 400) */}
          {fatalError && (
            <div className="rounded-xl border border-rose-200 bg-rose-50 p-5">
              <div className="flex items-start gap-2.5">
                <XCircle className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
                <div className="w-full">
                  <h3 className="text-sm font-bold text-rose-900">{fatalError}</h3>
                  {fatalErrors.length > 0 && (
                    <div className="mt-3 overflow-x-auto rounded-xl border border-rose-200 bg-white">
                      <table className="min-w-full divide-y divide-rose-100 text-xs">
                        <thead className="bg-rose-50/70 text-left font-bold text-rose-900">
                          <tr>
                            <th className="px-3 py-2">Sheet</th>
                            <th className="px-3 py-2">Dòng</th>
                            <th className="px-3 py-2">Cột</th>
                            <th className="px-3 py-2">Chi tiết lỗi</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-rose-100 text-rose-800">
                          {fatalErrors.map((err, idx) => (
                            <tr key={idx}>
                              <td className="px-3 py-2 font-semibold">{err.sheet}</td>
                              <td className="px-3 py-2">{err.rowNumber ?? '—'}</td>
                              <td className="px-3 py-2 font-mono">{err.column}</td>
                              <td className="px-3 py-2">{err.message}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>
          )}

          {/* Preview Results */}
          {validation && (
            <div className="space-y-5 rounded-xl border border-slate-200 bg-white p-5">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between border-b border-slate-100 pb-4">
                <div>
                  <h2 className="text-base font-bold text-[#111936]">Kết quả kiểm tra trước khi nhập</h2>
                  <p className="text-xs text-[#5c6580]">
                    Dữ liệu chưa được lưu chính thức. Chính sách xử lý trùng: <strong>{validation.duplicatePolicy}</strong>
                  </p>
                </div>
                <button
                  type="button"
                  disabled={!validation.canConfirm || confirming}
                  onClick={() => {
                    setConfirmError('');
                    setConfirmOpen(true);
                  }}
                  className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-700 disabled:bg-slate-300 disabled:cursor-not-allowed"
                >
                  <Database className="h-4 w-4" />
                  Xác nhận nhập ({validation.validCount} câu)
                </button>
              </div>

              {/* Counts Grid */}
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                  <div className="text-[11px] font-semibold text-[#5c6580]">Tổng dòng câu hỏi</div>
                  <div className="mt-1 text-xl font-bold text-[#111936]">{validation.totalRows}</div>
                </div>
                <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 p-3">
                  <div className="text-[11px] font-semibold text-emerald-700">Hợp lệ</div>
                  <div className="mt-1 text-xl font-bold text-emerald-800">{validation.validCount}</div>
                </div>
                <div className="rounded-xl border border-rose-200 bg-rose-50/70 p-3">
                  <div className="text-[11px] font-semibold text-rose-700">Dòng lỗi</div>
                  <div className="mt-1 text-xl font-bold text-rose-800">{validation.invalidCount}</div>
                </div>
                <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-3">
                  <div className="text-[11px] font-semibold text-amber-800">Trùng mã</div>
                  <div className="mt-1 text-xl font-bold text-amber-900">{validation.duplicateCount}</div>
                </div>
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                  <div className="text-[11px] font-semibold text-[#5c6580]">Bỏ qua (SKIP)</div>
                  <div className="mt-1 text-xl font-bold text-[#111936]">{validation.skippedCount}</div>
                </div>
                <div className="rounded-xl border border-indigo-200 bg-indigo-50/70 p-3">
                  <div className="text-[11px] font-semibold text-indigo-700">Stimulus mới</div>
                  <div className="mt-1 text-xl font-bold text-indigo-900">{validation.newStimuliCount}</div>
                </div>
              </div>

              {/* Row-level Errors Table */}
              {rowErrors.length > 0 && (
                <div>
                  <h3 className="mb-2 text-sm font-bold text-rose-700">
                    Danh sách lỗi chi tiết ({rowErrors.length} lỗi)
                  </h3>
                  <div className="max-h-72 overflow-y-auto rounded-xl border border-rose-200">
                    <table className="min-w-full divide-y divide-rose-100 text-xs">
                      <thead className="bg-rose-50 text-left font-bold text-rose-900 sticky top-0">
                        <tr>
                          <th className="px-3 py-2.5">Sheet</th>
                          <th className="px-3 py-2.5">Dòng</th>
                          <th className="px-3 py-2.5">Cột</th>
                          <th className="px-3 py-2.5">Thông báo lỗi</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-rose-100 bg-white text-rose-800">
                        {rowErrors.map((err, idx) => (
                          <tr key={idx}>
                            <td className="px-3 py-2 font-semibold">{err.sheet}</td>
                            <td className="px-3 py-2 font-mono">{err.rowNumber}</td>
                            <td className="px-3 py-2 font-mono">{err.column}</td>
                            <td className="px-3 py-2">{err.message}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}

              {/* Stimulus Preview */}
              {stimulusPreviews.length > 0 && (
                <div>
                  <h3 className="mb-2 text-sm font-bold text-[#111936]">
                    Stimuli mới sẽ tạo ({stimulusPreviews.length})
                  </h3>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-3">
                    {stimulusPreviews.map((st, idx) => (
                      <div key={idx} className="rounded-xl border border-indigo-100 bg-indigo-50/40 px-3 py-2 text-xs">
                        <div className="font-mono font-bold text-indigo-900">{st.stimulusCode}</div>
                        <div className="text-[#5c6580] truncate">
                          {st.skill} · {st.stimulusType} · {st.title || 'Không tiêu đề'}
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Question Preview Rows */}
              <div>
                <h3 className="mb-2 text-sm font-bold text-[#111936]">
                  Xem trước dòng câu hỏi ({previewRows.length})
                </h3>
                {previewRows.length === 0 ? (
                  <EmptyState title="Không có dòng câu hỏi nào" description="Kiểm tra lại sheet Questions trong file Excel." />
                ) : (
                  <div className="max-h-96 overflow-auto rounded-xl border border-slate-200">
                    <table className="min-w-full divide-y divide-slate-200 text-xs">
                      <thead className="bg-slate-50 text-left font-bold text-[#111936] sticky top-0">
                        <tr>
                          <th className="px-3 py-2.5">Dòng</th>
                          <th className="px-3 py-2.5">Mã câu hỏi</th>
                          <th className="px-3 py-2.5">Skill / Part</th>
                          <th className="px-3 py-2.5">Loại</th>
                          <th className="px-3 py-2.5">Nội dung tóm tắt</th>
                          <th className="px-3 py-2.5">Trạng thái</th>
                          <th className="px-3 py-2.5">Ghi chú</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100 bg-white">
                        {previewRows.map((row, idx) => (
                          <tr key={idx} className="hover:bg-slate-50/70">
                            <td className="px-3 py-2 font-mono text-[#5c6580]">{row.rowNumber}</td>
                            <td className="px-3 py-2 font-mono font-semibold text-[#111936]">{row.questionCode || '—'}</td>
                            <td className="px-3 py-2 text-[#111936]">
                              {row.skill || '—'} · {row.partCode || '—'}
                            </td>
                            <td className="px-3 py-2 font-semibold text-[#5c6580]">{row.questionType || '—'}</td>
                            <td className="px-3 py-2 max-w-xs truncate text-[#5c6580]">{row.content || '—'}</td>
                            <td className="px-3 py-2">
                              <StatusBadge status={row.status} />
                            </td>
                            <td className="px-3 py-2 text-[#5c6580]">{row.note || '—'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>
      )}

      {/* ==================== TAB 2: EXPORT ==================== */}
      {activeTab === 'export' && (
        <div className="space-y-6">
          {metaLoading ? (
            <LoadingState label="Đang tải danh mục Part, Chủ đề & Mức độ..." />
          ) : metaError ? (
            <ErrorState message={metaError} onRetry={loadCategories} />
          ) : (
            <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
              {/* Export 1: Questions */}
              <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
                <div>
                  <div className="flex items-center gap-2 text-[#16204f]">
                    <Database className="h-5 w-5" />
                    <h2 className="text-base font-bold">1. Xuất Ngân hàng Câu hỏi</h2>
                  </div>
                  <p className="mt-1 text-xs text-[#5c6580]">
                    Xuất file <code>.xlsx</code> gồm 2 sheet <code>Questions</code> &amp; <code>Stimuli</code> hoặc file <code>.csv</code>.
                  </p>

                  <div className="mt-4 space-y-3 text-xs">
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Từ khóa</label>
                      <input
                        type="text"
                        placeholder="Mã câu hỏi hoặc nội dung..."
                        value={qFilter.search}
                        onChange={(e) => setQFilter((s) => ({ ...s, search: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs"
                      />
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <label className="mb-1 block font-semibold text-[#111936]">Kỹ năng</label>
                        <select
                          value={qFilter.skill}
                          onChange={(e) => setQFilter((s) => ({ ...s, skill: e.target.value, part: '' }))}
                          className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                        >
                          {SKILL_OPTIONS.map((sk) => (
                            <option key={sk} value={sk}>{sk === 'ALL' ? 'Tất cả' : sk}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label className="mb-1 block font-semibold text-[#111936]">Part</label>
                        <select
                          value={qFilter.part}
                          onChange={(e) => setQFilter((s) => ({ ...s, part: e.target.value }))}
                          className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                        >
                          <option value="">Tất cả Part</option>
                          {filteredParts.map((p) => (
                            <option key={p.id} value={p.code}>{p.code}</option>
                          ))}
                        </select>
                      </div>
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <label className="mb-1 block font-semibold text-[#111936]">Chủ đề</label>
                        <select
                          value={qFilter.topicId}
                          onChange={(e) => setQFilter((s) => ({ ...s, topicId: e.target.value }))}
                          className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                        >
                          <option value="">Tất cả</option>
                          {topics.map((t) => (
                            <option key={t.id} value={t.id}>{t.name}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label className="mb-1 block font-semibold text-[#111936]">Mức độ</label>
                        <select
                          value={qFilter.levelId}
                          onChange={(e) => setQFilter((s) => ({ ...s, levelId: e.target.value }))}
                          className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                        >
                          <option value="">Tất cả</option>
                          {levels.map((l) => (
                            <option key={l.id} value={l.id}>{l.name}</option>
                          ))}
                        </select>
                      </div>
                    </div>
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Loại câu hỏi</label>
                      <select
                        value={qFilter.questionType}
                        onChange={(e) => setQFilter((s) => ({ ...s, questionType: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                      >
                        <option value="ALL">Tất cả (MCQ / SPEAKING / WRITING)</option>
                        <option value="MCQ">MCQ (Trắc nghiệm)</option>
                        <option value="SPEAKING">SPEAKING</option>
                        <option value="WRITING">WRITING</option>
                      </select>
                    </div>
                  </div>
                </div>

                <div className="mt-5 flex gap-2">
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('q_xlsx', () => importExportApi.exportQuestions({ ...qFilter, format: 'xlsx' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg bg-[#16204f] px-3 py-2.5 text-xs font-semibold text-white hover:bg-[#0f1738] disabled:opacity-60"
                  >
                    {downloadingKey === 'q_xlsx' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .xlsx
                  </button>
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('q_csv', () => importExportApi.exportQuestions({ ...qFilter, format: 'csv' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-xs font-semibold text-[#111936] hover:bg-slate-50 disabled:opacity-60"
                  >
                    {downloadingKey === 'q_csv' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .csv
                  </button>
                </div>
              </div>

              {/* Export 2: Exams */}
              <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
                <div>
                  <div className="flex items-center gap-2 text-[#16204f]">
                    <Layers className="h-5 w-5" />
                    <h2 className="text-base font-bold">2. Xuất Đề thi &amp; Cấu trúc Đề</h2>
                  </div>
                  <p className="mt-1 text-xs text-[#5c6580]">
                    File <code>.xlsx</code> gồm 3 sheet: <code>Exams</code>, <code>Exam_Sections</code> và <code>Exam_Questions</code>.
                  </p>

                  <div className="mt-4 space-y-3 text-xs">
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Tìm kiếm đề thi</label>
                      <input
                        type="text"
                        placeholder="Tên đề hoặc mã đề..."
                        value={eFilter.search}
                        onChange={(e) => setEFilter((s) => ({ ...s, search: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Trạng thái công khai</label>
                      <select
                        value={eFilter.isPublic}
                        onChange={(e) => setEFilter((s) => ({ ...s, isPublic: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                      >
                        <option value="">Tất cả trạng thái</option>
                        <option value="true">Đang công khai (Public)</option>
                        <option value="false">Bản nháp (Private)</option>
                      </select>
                    </div>
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Trọng tâm kỹ năng</label>
                      <select
                        value={eFilter.skill}
                        onChange={(e) => setEFilter((s) => ({ ...s, skill: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                      >
                        {SKILL_OPTIONS.map((sk) => (
                          <option key={sk} value={sk}>{sk === 'ALL' ? 'Tất cả kỹ năng' : sk}</option>
                        ))}
                      </select>
                    </div>
                  </div>
                </div>

                <div className="mt-5 flex gap-2">
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('e_xlsx', () => importExportApi.exportExams({ ...eFilter, format: 'xlsx' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg bg-[#16204f] px-3 py-2.5 text-xs font-semibold text-white hover:bg-[#0f1738] disabled:opacity-60"
                  >
                    {downloadingKey === 'e_xlsx' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .xlsx
                  </button>
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('e_csv', () => importExportApi.exportExams({ ...eFilter, format: 'csv' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-xs font-semibold text-[#111936] hover:bg-slate-50 disabled:opacity-60"
                  >
                    {downloadingKey === 'e_csv' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .csv
                  </button>
                </div>
              </div>

              {/* Export 3: Analytics */}
              <div className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5">
                <div>
                  <div className="flex items-center gap-2 text-[#16204f]">
                    <BarChart3 className="h-5 w-5" />
                    <h2 className="text-base font-bold">3. Xuất Báo cáo Thống kê</h2>
                  </div>
                  <p className="mt-1 text-xs text-[#5c6580]">
                    Tổng hợp KPI, phân bổ câu hỏi, lượt làm bài theo ngày và phổ điểm theo bộ lọc.
                  </p>

                  <div className="mt-4 space-y-3 text-xs">
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Khoảng thời gian</label>
                      <select
                        value={aFilter.preset}
                        onChange={(e) => setAFilter((s) => ({ ...s, preset: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                      >
                        {PRESET_OPTIONS.map((p) => (
                          <option key={p.value} value={p.value}>{p.label}</option>
                        ))}
                      </select>
                    </div>
                    {aFilter.preset === 'CUSTOM' && (
                      <div className="grid grid-cols-2 gap-2">
                        <div>
                          <label className="mb-1 block font-semibold text-[#111936]">Từ ngày</label>
                          <input
                            type="date"
                            value={aFilter.startDate}
                            onChange={(e) => setAFilter((s) => ({ ...s, startDate: e.target.value }))}
                            className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block font-semibold text-[#111936]">Đến ngày</label>
                          <input
                            type="date"
                            value={aFilter.endDate}
                            onChange={(e) => setAFilter((s) => ({ ...s, endDate: e.target.value }))}
                            className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                          />
                        </div>
                      </div>
                    )}
                    <div>
                      <label className="mb-1 block font-semibold text-[#111936]">Lọc kỹ năng</label>
                      <select
                        value={aFilter.skill}
                        onChange={(e) => setAFilter((s) => ({ ...s, skill: e.target.value }))}
                        className="w-full rounded-lg border border-slate-200 px-2.5 py-2 text-xs"
                      >
                        {SKILL_OPTIONS.map((sk) => (
                          <option key={sk} value={sk}>{sk === 'ALL' ? 'Tất cả kỹ năng' : sk}</option>
                        ))}
                      </select>
                    </div>
                    <button
                      type="button"
                      onClick={loadCategories}
                      className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#16204f] hover:underline"
                    >
                      <RefreshCw className="h-3 w-3" /> Làm mới danh mục lọc
                    </button>
                  </div>
                </div>

                <div className="mt-5 flex gap-2">
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('analytics_xlsx', () => importExportApi.exportAnalytics({ ...aFilter, format: 'xlsx' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg bg-[#16204f] px-3 py-2.5 text-xs font-semibold text-white hover:bg-[#0f1738] disabled:opacity-60"
                  >
                    {downloadingKey === 'analytics_xlsx' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .xlsx
                  </button>
                  <button
                    type="button"
                    disabled={!!downloadingKey}
                    onClick={() => handleExport('analytics_csv', () => importExportApi.exportAnalytics({ ...aFilter, format: 'csv' }))}
                    className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-xs font-semibold text-[#111936] hover:bg-slate-50 disabled:opacity-60"
                  >
                    {downloadingKey === 'analytics_csv' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FileDown className="h-3.5 w-3.5" />}
                    Xuất .csv
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Confirmation Modal before writing */}
      <ConfirmModal
        open={confirmOpen}
        title="Xác nhận Import dữ liệu câu hỏi"
        message={`Bạn sắp ghi ${validation?.validCount || 0} câu hỏi và ${validation?.newStimuliCount || 0} Stimulus mới vào ngân hàng câu hỏi.`}
        detail={
          validation?.skippedCount > 0
            ? `${validation.skippedCount} câu hỏi trùng mã sẽ được bỏ qua theo lựa chọn SKIP. Toàn bộ thao tác ghi được xử lý đồng bộ.`
            : 'Dữ liệu hợp lệ sẽ được ghi đồng bộ vào ngân hàng câu hỏi.'
        }
        confirmLabel="Thực hiện Import"
        loading={confirming}
        error={confirmError}
        onConfirm={handleConfirmImport}
        onClose={() => !confirming && setConfirmOpen(false)}
      />
    </div>
  );
}
