export const API_BASE = '';
export const CSRF_HEADER_NAME = 'X-CSRF-TOKEN';

const SAFE_HTTP_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);

let unauthorizedHandler = null;
let csrfErrorHandler = null;

// Lưu CSRF token thuần trong bộ nhớ ứng dụng (không dùng localStorage/URL/sessionStorage)
let csrfTokenMemory = null;
let csrfFetchPromise = null;
let csrfGeneration = 0;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = typeof handler === 'function' ? handler : null;
}

export function setCsrfErrorHandler(handler) {
  csrfErrorHandler = typeof handler === 'function' ? handler : null;
}

export function clearCsrfToken() {
  csrfGeneration += 1;
  csrfTokenMemory = null;
  csrfFetchPromise = null;
}

const IGNORED_401_PATHS = new Set([
  '/api/auth/login',
  '/api/auth/me',
  '/api/dangnhap/kiemTraDangNhap',
  '/api/dang-nhap/kiemTraDangNhap',
]);

export class ApiError extends Error {
  constructor(message, status, data = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.data = data;
  }
}

async function parseResponseBody(response) {
  const rawText = await response.text();
  if (!rawText) {
    return null;
  }
  const trimmed = rawText.trim();
  if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
    try {
      return JSON.parse(trimmed);
    } catch {
      return rawText;
    }
  }
  return rawText;
}

async function fetchFreshCsrfToken(expectedGeneration) {
  let response;
  try {
    response = await fetch(`${API_BASE}/api/auth/csrf`, {
      method: 'GET',
      credentials: 'include',
      headers: { Accept: 'application/json' },
      cache: 'no-store',
    });
  } catch {
    throw new ApiError('Không thể kết nối đến máy chủ Backend.', 0, null);
  }

  const data = await parseResponseBody(response);
  if (!response.ok || typeof data !== 'object' || data === null || !data.csrfToken) {
    const msg =
      (typeof data === 'object' && data !== null && (data.message || data.error)) ||
      `Không thể khởi tạo mã bảo mật CSRF (HTTP ${response.status}).`;
    throw new ApiError(msg, response.status, data);
  }

  if (expectedGeneration === csrfGeneration) {
    csrfTokenMemory = data.csrfToken;
  }
  return data.csrfToken;
}

export async function ensureCsrfToken() {
  if (csrfTokenMemory) {
    return csrfTokenMemory;
  }
  if (csrfFetchPromise) {
    return csrfFetchPromise;
  }
  const gen = csrfGeneration;
  const promise = fetchFreshCsrfToken(gen).finally(() => {
    if (csrfFetchPromise === promise) {
      csrfFetchPromise = null;
    }
  });
  csrfFetchPromise = promise;
  return promise;
}

export async function refreshCsrfToken() {
  csrfGeneration += 1;
  const gen = csrfGeneration;
  csrfTokenMemory = null;
  const promise = fetchFreshCsrfToken(gen).finally(() => {
    if (csrfFetchPromise === promise) {
      csrfFetchPromise = null;
    }
  });
  csrfFetchPromise = promise;
  return promise;
}

export async function apiRequest(path, options = {}) {
  const { headers, body, returnHeaders = false, ...rest } = options;

  const method = String(rest.method || 'GET').toUpperCase();
  const cleanPath = path.split('?')[0];
  const requiresCsrf = !SAFE_HTTP_METHODS.has(method);

  let csrfHeader = {};
  if (requiresCsrf) {
    const token = await ensureCsrfToken();
    csrfHeader = { [CSRF_HEADER_NAME]: token };
  }

  const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;
  const resolvedHeaders = {
    ...(body !== undefined && !isFormData ? { 'Content-Type': 'application/json' } : {}),
    ...csrfHeader,
    ...headers,
  };

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      credentials: 'include',
      ...rest,
      method,
      headers: resolvedHeaders,
      body:
        body === undefined
          ? undefined
          : isFormData || typeof body === 'string'
            ? body
            : JSON.stringify(body),
    });
  } catch {
    throw new ApiError('Không thể kết nối đến máy chủ Backend.', 0, null);
  }

  const data = await parseResponseBody(response);
  const messageFromData =
    typeof data === 'object' && data !== null
      ? data.message || data.error
      : typeof data === 'string' && data.trim()
        ? data.trim()
        : null;

  if (!response.ok) {
    if (response.status === 401) {
      if (!IGNORED_401_PATHS.has(cleanPath)) {
        clearCsrfToken();
        if (unauthorizedHandler) {
          unauthorizedHandler(path, messageFromData);
        }
      }
    } else if (
      response.status === 403 &&
      typeof data === 'object' &&
      data !== null &&
      data.csrfError === true
    ) {
      // Không tự động replay request ghi để tránh lặp vô hạn hoặc gửi trùng lặp giao dịch
      clearCsrfToken();
      if (csrfErrorHandler && cleanPath !== '/api/auth/csrf') {
        csrfErrorHandler(path, messageFromData);
      }
    }

    throw new ApiError(
      messageFromData || `Yêu cầu thất bại (HTTP ${response.status}).`,
      response.status,
      data
    );
  }

  if (typeof data === 'object' && data !== null && data.success === false) {
    throw new ApiError(data.message || 'Thao tác không thành công.', response.status, data);
  }

  if (typeof data === 'string' && /thất bại/i.test(data)) {
    throw new ApiError(data, response.status, data);
  }

  if (returnHeaders) {
    return { data, headers: response.headers, status: response.status };
  }
  return data;
}

export async function downloadBlob(path, fallbackFilename = 'export.bin') {
  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: 'GET',
      credentials: 'include',
      cache: 'no-store',
    });
  } catch {
    throw new ApiError('Không thể kết nối đến máy chủ Backend.', 0, null);
  }

  if (!response.ok) {
    const errData = await parseResponseBody(response);
    const msg =
      (typeof errData === 'object' && errData !== null && (errData.message || errData.error)) ||
      `Tải tệp thất bại (HTTP ${response.status}).`;
    if (response.status === 401 && unauthorizedHandler) {
      clearCsrfToken();
      unauthorizedHandler(path, msg);
    }
    throw new ApiError(msg, response.status, errData);
  }

  const blob = await response.blob();
  const disposition = response.headers.get('Content-Disposition') || '';
  const match = /filename\*?=(?:UTF-8'')?["']?([^"';\n]+)["']?/i.exec(disposition);
  const filename = match?.[1] ? decodeURIComponent(match[1]) : fallbackFilename;

  const url = URL.createObjectURL(blob);
  try {
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    link.click();
    link.remove();
  } finally {
    URL.revokeObjectURL(url);
  }
  return filename;
}
