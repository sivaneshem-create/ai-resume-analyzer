const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081').replace(/\/+$/, '');

async function requestJson(path, options = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...options.headers,
    },
    ...options,
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const errorBody = await response.json();
      if (errorBody?.message) {
        message = errorBody.message;
      }
    } catch {
      // Keep default status message
    }
    throw new Error(message);
  }

  return response.json();
}

export function fetchHealth() {
  return requestJson('/api/health');
}

export function fetchDashboardSummary() {
  return requestJson('/api/dashboard/summary');
}

export function fetchResumes() {
  return requestJson('/api/resumes');
}

export function fetchResumeById(id) {
  return requestJson(`/api/resumes/${id}`);
}

export function startAnalysis(payload) {
  return requestJson('/api/analyses', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function fetchAnalyses() {
  return requestJson('/api/analyses');
}

export function fetchAnalysisById(id) {
  return requestJson(`/api/analyses/${id}`);
}

export function uploadResume(file, onProgress) {
  return new Promise((resolve, reject) => {
    const formData = new FormData();
    formData.append('file', file);

    const xhr = new XMLHttpRequest();
    xhr.open('POST', `${API_BASE_URL}/api/resumes/upload`);

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && typeof onProgress === 'function') {
        const percent = Math.round((event.loaded / event.total) * 100);
        onProgress(percent);
      }
    };

    xhr.onload = () => {
      let body = null;
      try {
        body = xhr.responseText ? JSON.parse(xhr.responseText) : null;
      } catch {
        body = null;
      }

      if (xhr.status >= 200 && xhr.status < 300) {
        if (typeof onProgress === 'function') onProgress(100);
        resolve(body);
      } else {
        reject(new Error(body?.message || `Upload failed (${xhr.status})`));
      }
    };

    xhr.onerror = () => {
      reject(new Error('Network error while uploading resume. Check backend connectivity on port 8081.'));
    };

    xhr.send(formData);
  });
}

export { API_BASE_URL };
