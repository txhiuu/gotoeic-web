import { apiRequest, clearCsrfToken, downloadBlob, refreshCsrfToken } from './client';

async function syncCsrfAfterAuthTransition() {
  try {
    await refreshCsrfToken();
  } catch {
    clearCsrfToken();
  }
}

export const authApi = {
  login: async (credentials) => {
    const data = await apiRequest('/api/auth/login', {
      method: 'POST',
      body: {
        email: credentials.email,
        password: credentials.password,
        matKhau: credentials.password,
      },
    });
    await syncCsrfAfterAuthTransition();
    return data;
  },

  register: ({ email, password, fullName }) =>
    apiRequest('/api/auth/register', {
      method: 'POST',
      body: { email, password, fullName },
    }),

  me: () => apiRequest('/api/auth/me', { method: 'GET' }),

  logout: async () => {
    try {
      return await apiRequest('/api/auth/logout', { method: 'POST' });
    } finally {
      await syncCsrfAfterAuthTransition();
    }
  },

  getProfile: () => apiRequest('/api/auth/profile', { method: 'GET' }),

  updateProfile: ({ fullName }) =>
    apiRequest('/api/auth/profile', {
      method: 'PUT',
      body: { fullName },
    }),

  changePassword: async ({ currentPassword, newPassword, confirmPassword }) => {
    const data = await apiRequest('/api/auth/change-password', {
      method: 'POST',
      body: { currentPassword, newPassword, confirmPassword },
    });
    await syncCsrfAfterAuthTransition();
    return data;
  },

  forgotPassword: ({ email }) =>
    apiRequest('/api/auth/forgot-password', {
      method: 'POST',
      body: { email },
    }),

  validateResetToken: (token) =>
    apiRequest(`/api/auth/reset-password/validate?token=${encodeURIComponent(token || '')}`, {
      method: 'GET',
    }),

  resetPassword: ({ token, newPassword, confirmPassword }) =>
    apiRequest('/api/auth/reset-password', {
      method: 'POST',
      body: { token, newPassword, confirmPassword },
    }),
};

export const examApi = {
  list: async ({ page, size, search, skill } = {}) => {
    const params = new URLSearchParams();
    if (page != null) params.set('page', String(page));
    if (size != null) params.set('size', String(size));
    if (search) params.set('search', search);
    if (skill && skill !== 'all') params.set('skill', skill);

    const query = params.toString();
    const { data, headers } = await apiRequest(`/api/exams${query ? `?${query}` : ''}`, {
      method: 'GET',
      returnHeaders: true,
    });
    const rows = Array.isArray(data) ? data : [];
    const totalCount = Number(headers.get('X-Total-Count')) || rows.length;
    return { items: rows, totalCount };
  },

  getById: (id, { skill, parts } = {}) => {
    const params = new URLSearchParams();
    if (skill) params.set('skill', skill);
    if (Array.isArray(parts) && parts.length > 0) params.set('parts', parts.join(','));
    else if (typeof parts === 'string' && parts.trim()) params.set('parts', parts.trim());
    const qs = params.toString();
    return apiRequest(`/api/exams/${id}${qs ? `?${qs}` : ''}`, { method: 'GET' });
  },

  getAdminById: (id) => apiRequest(`/api/admin/exams/${id}`, { method: 'GET' }),

  adminList: ({ page = 1, size = 10, search = '', isPublic = 'ALL', skill = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(size));
    if (search && search.trim()) params.set('search', search.trim());
    if (isPublic !== 'ALL' && isPublic !== '' && isPublic != null) {
      params.set('isPublic', String(isPublic));
    }
    if (skill && skill !== 'ALL') params.set('skill', skill);
    return apiRequest(`/api/admin/exams?${params.toString()}`, { method: 'GET' });
  },

  adminPreview: (id) => apiRequest(`/api/admin/exams/${id}/preview`, { method: 'GET' }),

  adminCreate: (payload) =>
    apiRequest('/api/admin/exams', { method: 'POST', body: payload }),

  adminUpdate: (id, payload) =>
    apiRequest(`/api/admin/exams/${id}`, { method: 'PUT', body: payload }),

  adminToggleVisibility: (id, isPublic) =>
    apiRequest(`/api/admin/exams/${id}/visibility`, {
      method: 'PATCH',
      body: { isPublic },
    }),

  adminUpdateSections: (id, sections) =>
    apiRequest(`/api/admin/exams/${id}/sections`, {
      method: 'PUT',
      body: { sections },
    }),

  adminAddQuestions: (id, questionIds) =>
    apiRequest(`/api/admin/exams/${id}/questions`, {
      method: 'POST',
      body: { questionIds },
    }),

  adminRemoveQuestion: (id, questionId) =>
    apiRequest(`/api/admin/exams/${id}/questions/${questionId}`, {
      method: 'DELETE',
    }),

  adminSaveComposition: (id, questionIds) =>
    apiRequest(`/api/admin/exams/${id}/questions/order`, {
      method: 'PUT',
      body: { questionIds },
    }),

  adminRemove: (id) => apiRequest(`/api/admin/exams/${id}`, { method: 'DELETE' }),

  create: (payload) => apiRequest('/api/exams', { method: 'POST', body: payload }),

  update: (id, payload) => apiRequest(`/api/exams/${id}`, { method: 'PUT', body: payload }),

  remove: (id) => apiRequest(`/api/exams/${id}`, { method: 'DELETE' }),

  uploadSpeakingRecording: (formData) =>
    apiRequest('/api/exam/speaking/upload-recording', {
      method: 'POST',
      body: formData,
    }),

  saveWritingDraft: (payload) =>
    apiRequest('/api/exam/writing/save-draft', {
      method: 'POST',
      body: payload,
    }),

  getDraft: (examId, draftKey = 'FULL_TEST_ALL') =>
    apiRequest(
      `/api/exam/${examId}/draft?draftKey=${encodeURIComponent(draftKey)}`,
      { method: 'GET' }
    ),

  saveDraft: (examId, payload) =>
    apiRequest(`/api/exam/${examId}/draft`, {
      method: 'PUT',
      body: payload,
    }),

  submit: ({
    examId,
    dsDapAnDaChon,
    autoSubmit,
    submissionId,
    sectionMode,
    skill,
    selectedParts,
    questionIds,
    durationSeconds,
    flaggedIds,
    writingResponses,
    speakingResponses,
    attemptKey,
    draftKey,
    topicId,
    levelId,
    limit,
    practiceToken,
  }) =>
    apiRequest('/api/exam/submit', {
      method: 'POST',
      body: {
        examId,
        dsDapAnDaChon,
        ...(autoSubmit !== undefined ? { autoSubmit } : {}),
        ...(submissionId ? { submissionId } : {}),
        ...(sectionMode ? { sectionMode } : {}),
        ...(skill ? { skill } : {}),
        ...(Array.isArray(selectedParts) && selectedParts.length > 0 ? { selectedParts } : {}),
        ...(Array.isArray(questionIds) && questionIds.length > 0 ? { questionIds } : {}),
        ...(durationSeconds !== undefined ? { durationSeconds } : {}),
        ...(Array.isArray(flaggedIds) && flaggedIds.length > 0 ? { flaggedIds } : {}),
        ...(writingResponses ? { writingResponses } : {}),
        ...(speakingResponses ? { speakingResponses } : {}),
        ...(attemptKey ? { attemptKey } : {}),
        ...(draftKey ? { draftKey } : {}),
        ...(topicId != null && topicId !== '' ? { topicId: Number(topicId) } : {}),
        ...(levelId != null && levelId !== '' ? { levelId: Number(levelId) } : {}),
        ...(limit != null && Number(limit) > 0 ? { limit: Number(limit) } : {}),
        ...(practiceToken ? { practiceToken } : {}),
      },
    }),
};

export const practiceApi = {
  getCategories: () => apiRequest('/api/categories/public', { method: 'GET' }),

  start: (payload) =>
    apiRequest('/api/practice/start', {
      method: 'POST',
      body: payload,
    }),
};

export const questionApi = {
  list: () => apiRequest('/api/admin/questions', { method: 'GET' }),

  listPaged: ({
    page = 1,
    size = 10,
    search = '',
    skill = 'ALL',
    part = 'ALL',
    topicId = '',
    levelId = '',
    questionType = 'ALL',
  } = {}) => {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(size));
    if (search && search.trim()) params.set('search', search.trim());
    if (skill && skill !== 'ALL') params.set('skill', skill);
    if (part && part !== 'ALL' && part !== 'all') params.set('part', part);
    if (topicId !== '' && topicId != null) params.set('topicId', String(topicId));
    if (levelId !== '' && levelId != null) params.set('levelId', String(levelId));
    if (questionType && questionType !== 'ALL') params.set('questionType', questionType);
    return apiRequest(`/api/admin/questions/paged?${params.toString()}`, { method: 'GET' });
  },

  getById: (id) => apiRequest(`/api/admin/questions/${id}`, { method: 'GET' }),

  create: (payload) => apiRequest('/api/questions', { method: 'POST', body: payload }),

  update: (id, payload) => apiRequest(`/api/questions/${id}`, { method: 'PUT', body: payload }),

  remove: (id) => apiRequest(`/api/questions/${id}`, { method: 'DELETE' }),

  unlinkExam: (questionId, examId) =>
    apiRequest(`/api/questions/${questionId}/exams/${examId}`, { method: 'DELETE' }),
};

export const historyApi = {
  getMine: ({ examType, skill } = {}) => {
    const params = new URLSearchParams();
    if (examType && examType !== 'ALL') params.set('examType', examType);
    if (skill && skill !== 'ALL') params.set('skill', skill);
    const qs = params.toString();
    return apiRequest(`/api/history${qs ? `?${qs}` : ''}`, { method: 'GET' });
  },

  getByUserId: (_ignoredUserId, options = {}) => historyApi.getMine(options),

  getDetails: (resultId) =>
    apiRequest(`/api/history/${resultId}/details`, { method: 'GET' }),
};

export const statsApi = {
  getAdminStatistics: () => apiRequest('/api/admin/statistics', { method: 'GET' }),

  getMe: ({ period = 'all' } = {}) => {
    const params = new URLSearchParams();
    if (period) params.set('period', period);
    const qs = params.toString();
    return apiRequest(`/api/stats/me${qs ? `?${qs}` : ''}`, { method: 'GET' });
  },

  getLeaderboard: ({ limit = 10 } = {}) => {
    const params = new URLSearchParams();
    if (limit != null) params.set('limit', String(limit));
    const qs = params.toString();
    return apiRequest(`/api/leaderboard${qs ? `?${qs}` : ''}`, { method: 'GET' });
  },
};

export const analyticsApi = {
  getSummary: ({ preset = 'ALL', startDate = '', endDate = '', skill = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    if (preset) params.set('preset', preset);
    if (startDate) params.set('startDate', startDate);
    if (endDate) params.set('endDate', endDate);
    if (skill && skill !== 'ALL') params.set('skill', skill);
    return apiRequest(`/api/admin/analytics/summary?${params.toString()}`, { method: 'GET' });
  },
  getQuestions: () => apiRequest('/api/admin/analytics/questions', { method: 'GET' }),
};

export const importExportApi = {
  downloadTemplate: () =>
    downloadBlob('/api/admin/import-export/template', 'GoToeic_Question_Import_Template.xlsx'),

  validateImport: (file, duplicatePolicy = 'REJECT') => {
    const fd = new FormData();
    fd.append('file', file);
    fd.append('duplicatePolicy', duplicatePolicy);
    return apiRequest('/api/admin/import-export/validate', {
      method: 'POST',
      body: fd,
    });
  },

  confirmImport: (batchToken, duplicatePolicy = 'REJECT') =>
    apiRequest('/api/admin/import-export/confirm', {
      method: 'POST',
      body: { batchToken, duplicatePolicy },
    }),

  exportQuestions: ({ format = 'xlsx', search = '', skill = 'ALL', part = 'ALL', topicId = '', levelId = '', questionType = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('format', format);
    if (search && search.trim()) params.set('search', search.trim());
    if (skill && skill !== 'ALL') params.set('skill', skill);
    if (part && part !== 'ALL') params.set('part', part);
    if (topicId !== '' && topicId != null) params.set('topicId', String(topicId));
    if (levelId !== '' && levelId != null) params.set('levelId', String(levelId));
    if (questionType && questionType !== 'ALL') params.set('questionType', questionType);
    return downloadBlob(`/api/admin/export/questions?${params.toString()}`, `gotoeic_questions.${format}`);
  },

  exportExams: ({ format = 'xlsx', search = '', isPublic = 'ALL', skill = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('format', format);
    if (search && search.trim()) params.set('search', search.trim());
    if (isPublic !== 'ALL' && isPublic !== '') params.set('isPublic', String(isPublic));
    if (skill && skill !== 'ALL') params.set('skill', skill);
    return downloadBlob(`/api/admin/export/exams?${params.toString()}`, `gotoeic_exams.${format}`);
  },

  exportAnalytics: ({ format = 'xlsx', preset = 'ALL', startDate = '', endDate = '', skill = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('format', format);
    if (preset) params.set('preset', preset);
    if (startDate) params.set('startDate', startDate);
    if (endDate) params.set('endDate', endDate);
    if (skill && skill !== 'ALL') params.set('skill', skill);
    return downloadBlob(`/api/admin/export/analytics?${params.toString()}`, `gotoeic_analytics.${format}`);
  },
};

export const userApi = {
  list: ({ page = 1, size = 10, search = '', role = 'ALL', status = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(size));
    if (search && search.trim()) params.set('search', search.trim());
    if (role && role !== 'ALL') params.set('role', role);
    if (status && status !== 'ALL') params.set('status', status);
    return apiRequest(`/api/users?${params.toString()}`, { method: 'GET' });
  },

  getById: (id) => apiRequest(`/api/users/${id}`, { method: 'GET' }),

  updateStatus: (id, isActive) =>
    apiRequest(`/api/users/${id}/status`, {
      method: 'PATCH',
      body: { isActive },
    }),
};

export const categoryAdminApi = {
  listParts: () => apiRequest('/api/admin/parts', { method: 'GET' }),
  createPart: (payload) => apiRequest('/api/admin/parts', { method: 'POST', body: payload }),
  updatePart: (id, payload) => apiRequest(`/api/admin/parts/${id}`, { method: 'PUT', body: payload }),
  deletePart: (id) => apiRequest(`/api/admin/parts/${id}`, { method: 'DELETE' }),

  listTopics: (search = '') => {
    const qs = search && search.trim() ? `?search=${encodeURIComponent(search.trim())}` : '';
    return apiRequest(`/api/admin/topics${qs}`, { method: 'GET' });
  },
  createTopic: (payload) => apiRequest('/api/admin/topics', { method: 'POST', body: payload }),
  updateTopic: (id, payload) => apiRequest(`/api/admin/topics/${id}`, { method: 'PUT', body: payload }),
  deleteTopic: (id) => apiRequest(`/api/admin/topics/${id}`, { method: 'DELETE' }),

  listLevels: () => apiRequest('/api/admin/levels', { method: 'GET' }),
  createLevel: (payload) => apiRequest('/api/admin/levels', { method: 'POST', body: payload }),
  updateLevel: (id, payload) => apiRequest(`/api/admin/levels/${id}`, { method: 'PUT', body: payload }),
  deleteLevel: (id) => apiRequest(`/api/admin/levels/${id}`, { method: 'DELETE' }),
};

export const stimulusApi = {
  list: ({ page = 1, size = 10, search = '', skill = 'ALL', partId = '', stimulusType = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(size));
    if (search && search.trim()) params.set('search', search.trim());
    if (skill && skill !== 'ALL') params.set('skill', skill);
    if (partId !== '' && partId != null) params.set('partId', String(partId));
    if (stimulusType && stimulusType !== 'ALL') params.set('stimulusType', stimulusType);
    return apiRequest(`/api/admin/stimuli?${params.toString()}`, { method: 'GET' });
  },
  getById: (id) => apiRequest(`/api/admin/stimuli/${id}`, { method: 'GET' }),
  create: (payload) => apiRequest('/api/admin/stimuli', { method: 'POST', body: payload }),
  update: (id, payload) => apiRequest(`/api/admin/stimuli/${id}`, { method: 'PUT', body: payload }),
  remove: (id) => apiRequest(`/api/admin/stimuli/${id}`, { method: 'DELETE' }),
};

export const mediaAdminApi = {
  list: ({ page = 1, size = 10, search = '', mediaType = 'ALL' } = {}) => {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(size));
    if (search && search.trim()) params.set('search', search.trim());
    if (mediaType && mediaType !== 'ALL') params.set('mediaType', mediaType);
    return apiRequest(`/api/admin/media?${params.toString()}`, { method: 'GET' });
  },
  upload: (formData) =>
    apiRequest('/api/admin/media/upload', {
      method: 'POST',
      body: formData,
    }),
  replace: (id, formData) =>
    apiRequest(`/api/admin/media/${id}/replace`, {
      method: 'POST',
      body: formData,
    }),
  remove: (id) => apiRequest(`/api/admin/media/${id}`, { method: 'DELETE' }),
};
