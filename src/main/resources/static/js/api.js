async function requestJson(url, options = {}) {
  const { headers, ...rest } = options;
  const response = await fetch(url, {
    ...rest,
    headers: {
      'Accept': 'application/json',
      ...(rest.body ? { 'Content-Type': 'application/json' } : {}),
      ...(headers || {})
    }
  });

  let payload = null;
  try {
    payload = await response.json();
  } catch {
    payload = null;
  }

  if (!response.ok || (payload && payload.code !== 0)) {
    const msg = payload?.message || `请求失败（HTTP ${response.status}）`;
    const err = new Error(msg);
    err.status = response.status;
    throw err;
  }

  return payload ? payload.data : null;
}

export const api = {
  listCategories() {
    return requestJson('/api/v1/categories');
  },
  createCategory(data) {
    return requestJson('/api/v1/categories', { method: 'POST', body: JSON.stringify(data) });
  },
  updateCategory(id, data) {
    return requestJson(`/api/v1/categories/${id}`, { method: 'PUT', body: JSON.stringify(data) });
  },
  deleteCategory(id) {
    return requestJson(`/api/v1/categories/${id}`, { method: 'DELETE' });
  },

  listSystems({ categoryId, status, keyword } = {}) {
    const params = new URLSearchParams();
    if (categoryId) params.set('categoryId', categoryId);
    if (status) params.set('status', status);
    if (keyword && keyword.trim()) params.set('keyword', keyword.trim());
    const qs = params.toString();
    return requestJson(`/api/v1/systems${qs ? '?' + qs : ''}`);
  },
  getSystem(id) {
    return requestJson(`/api/v1/systems/${id}`);
  },
  createSystem(data) {
    return requestJson('/api/v1/systems', { method: 'POST', body: JSON.stringify(data) });
  },
  updateSystem(id, data) {
    return requestJson(`/api/v1/systems/${id}`, { method: 'PUT', body: JSON.stringify(data) });
  },
  deleteSystem(id) {
    return requestJson(`/api/v1/systems/${id}`, { method: 'DELETE' });
  },

  deleteFile(id) {
    return requestJson(`/api/v1/files/${id}`, { method: 'DELETE' });
  },

  uploadFile(file, bizType, onProgress, onCreateXhr) {
    return new Promise((resolve, reject) => {
      const formData = new FormData();
      formData.append('file', file);
      formData.append('bizType', bizType);

      const xhr = new XMLHttpRequest();
      if (typeof onCreateXhr === 'function') {
        onCreateXhr(xhr);
      }
      xhr.open('POST', '/api/v1/files/upload');
      xhr.responseType = 'json';

      xhr.upload.onprogress = (e) => {
        if (e.lengthComputable && typeof onProgress === 'function') {
          onProgress(Math.round((e.loaded / e.total) * 100));
        }
      };

      xhr.onload = () => {
        const res = xhr.response || {};
        if (xhr.status >= 200 && xhr.status < 300 && res.code === 0) {
          resolve(res.data);
        } else {
          reject(new Error(res.message || `上传失败（HTTP ${xhr.status}）`));
        }
      };

      xhr.onabort = () => reject(new Error('UPLOAD_ABORTED'));
      xhr.onerror = () => reject(new Error('网络中断，文件上传失败'));
      xhr.send(formData);
    });
  }
};
