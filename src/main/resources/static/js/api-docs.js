import { escapeHtml, copyToClipboard, showToast, formatBytes } from './utils.js?v=20261204';
import { initSciFiBackground } from './scifi-bg.js?v=20261204';

initSciFiBackground('scifiBgCanvas', { mode: 'app' });

const METHOD_ORDER = { GET: 1, POST: 2, PUT: 3, DELETE: 4, PATCH: 5 };
const METHOD_CN = { GET: '查询', POST: '新增/上传', PUT: '更新', DELETE: '删除', PATCH: '局部更新' };
const IN_CN = { path: '路径参数', query: '查询参数', header: '请求头' };

const state = {
  spec: null,
  endpoints: [],
  tags: [],
  schemas: [],
  selectedType: 'overview', // 'overview' | 'endpoint' | 'schema'
  selectedId: null,
  search: ''
};

const els = {
  sidebar: document.getElementById('apiSidebar'),
  sidebarBackdrop: document.getElementById('apiSidebarBackdrop'),
  btnToggleSidebar: document.getElementById('btnToggleApiSidebar'),
  apiVersionBadge: document.getElementById('apiVersionBadge'),
  apiAuthStatus: document.getElementById('apiAuthStatus'),
  apiSearchInput: document.getElementById('apiSearchInput'),
  endpointTotalBadge: document.getElementById('endpointTotalBadge'),
  apiNavTree: document.getElementById('apiNavTree'),
  apiLoading: document.getElementById('apiLoading'),
  apiContent: document.getElementById('apiContent')
};

async function refreshAuthStatus() {
  if (!els.apiAuthStatus) return;
  try {
    const res = await fetch('/api/v1/auth/me', { headers: { Accept: 'application/json' } });
    if (res.ok) {
      const json = await res.json();
      const u = json.data;
      els.apiAuthStatus.textContent = `已登录：${u.displayName} (${u.roleLabel})`;
      els.apiAuthStatus.href = '/';
      return;
    }
  } catch { /* ignore */ }
  els.apiAuthStatus.textContent = '未登录（点击去登录）';
  els.apiAuthStatus.href = '/login.html';
}

async function init() {
  bindEvents();
  refreshAuthStatus();
  try {
    const res = await fetch('/v3/api-docs', { headers: { Accept: 'application/json' } });
    if (!res.ok) throw new Error(`加载接口规范失败（HTTP ${res.status}）`);
    const spec = await res.json();
    state.spec = spec;
    parseSpec(spec);
    els.apiVersionBadge.textContent = `v${spec.info?.version || '1.0.0'}`;
    els.endpointTotalBadge.textContent = String(state.endpoints.length);
    els.apiLoading.classList.add('hidden');
    els.apiContent.classList.remove('hidden');
    renderNav();
    renderOverview();
  } catch (err) {
    els.apiLoading.innerHTML = `<div class="error-banner">${escapeHtml(err.message)}</div>`;
  }
}

function bindEvents() {
  els.btnToggleSidebar.addEventListener('click', () => {
    const open = els.sidebar.classList.toggle('open');
    els.sidebarBackdrop.classList.toggle('hidden', !open);
  });
  els.sidebarBackdrop.addEventListener('click', closeMobileSidebar);
  els.apiSearchInput.addEventListener('input', () => {
    state.search = els.apiSearchInput.value.trim().toLowerCase();
    renderNav();
  });
}

function closeMobileSidebar() {
  els.sidebar.classList.remove('open');
  els.sidebarBackdrop.classList.add('hidden');
}

function parseSpec(spec) {
  const tagDescMap = new Map();
  (spec.tags || []).forEach((t) => tagDescMap.set(t.name, t.description || ''));

  const endpoints = [];
  for (const [path, methods] of Object.entries(spec.paths || {})) {
    for (const [rawMethod, op] of Object.entries(methods || {})) {
      const method = rawMethod.toUpperCase();
      if (!METHOD_ORDER[method]) continue;
      const tag = (op.tags && op.tags[0]) || '通用接口';
      endpoints.push({
        id: `${method} ${path}`,
        method,
        path,
        tag,
        tagDescription: tagDescMap.get(tag) || '',
        summary: op.summary || path,
        description: op.description || '',
        parameters: op.parameters || [],
        requestBody: op.requestBody || null,
        responses: op.responses || {}
      });
    }
  }

  endpoints.sort((a, b) => {
    if (a.tag !== b.tag) return a.tag.localeCompare(b.tag, 'zh-CN');
    const pathCmp = a.path.localeCompare(b.path);
    if (pathCmp !== 0) return pathCmp;
    return (METHOD_ORDER[a.method] || 99) - (METHOD_ORDER[b.method] || 99);
  });

  state.endpoints = endpoints;

  const grouped = new Map();
  for (const ep of endpoints) {
    if (!grouped.has(ep.tag)) {
      grouped.set(ep.tag, { name: ep.tag, description: ep.tagDescription, items: [] });
    }
    grouped.get(ep.tag).items.push(ep);
  }
  state.tags = [...grouped.values()];

  const schemas = Object.entries(spec.components?.schemas || {})
    .filter(([name]) => !name.startsWith('ApiResponse'))
    .map(([name, schema]) => ({ name, description: schema.description || '', schema }))
    .sort((a, b) => a.name.localeCompare(b.name));
  state.schemas = schemas;
}

function renderNav() {
  const q = state.search;
  const parts = [];

  parts.push(`
    <div class="nav-group-list">
      <button class="api-nav-btn ${state.selectedType === 'overview' ? 'active' : ''}" data-nav="overview" type="button">
        <div class="api-nav-meta">
          <div class="api-nav-summary">接口总览与使用说明</div>
          <div class="api-nav-path">${escapeHtml(window.location.origin)}</div>
        </div>
      </button>
    </div>
  `);

  for (const group of state.tags) {
    const filtered = group.items.filter((ep) =>
      !q
      || ep.path.toLowerCase().includes(q)
      || ep.summary.toLowerCase().includes(q)
      || ep.tag.toLowerCase().includes(q)
      || ep.method.toLowerCase().includes(q)
    );
    if (!filtered.length) continue;

    parts.push(`
      <div>
        <div class="nav-group-title">
          <span>${escapeHtml(group.name)}</span>
          <span class="cat-nav-count">${filtered.length}</span>
        </div>
        <div class="nav-group-list">
          ${filtered.map((ep) => `
            <button class="api-nav-btn ${state.selectedType === 'endpoint' && state.selectedId === ep.id ? 'active' : ''}"
                    data-nav="endpoint" data-id="${escapeHtml(ep.id)}" type="button" title="${escapeHtml(ep.summary)}">
              <span class="method-badge method-${ep.method}">${ep.method}</span>
              <div class="api-nav-meta">
                <div class="api-nav-summary">${escapeHtml(ep.summary)}</div>
                <div class="api-nav-path">${escapeHtml(ep.path)}</div>
              </div>
            </button>
          `).join('')}
        </div>
      </div>
    `);
  }

  const filteredSchemas = state.schemas.filter((s) =>
    !q || s.name.toLowerCase().includes(q) || s.description.toLowerCase().includes(q)
  );
  if (filteredSchemas.length) {
    parts.push(`
      <div>
        <div class="nav-group-title">
          <span>数据模型定义</span>
          <span class="cat-nav-count">${filteredSchemas.length}</span>
        </div>
        <div class="nav-group-list">
          ${filteredSchemas.map((s) => `
            <button class="api-nav-btn ${state.selectedType === 'schema' && state.selectedId === s.name ? 'active' : ''}"
                    data-nav="schema" data-id="${escapeHtml(s.name)}" type="button">
              <div class="api-nav-meta">
                <div class="api-nav-summary">${escapeHtml(s.description || s.name)}</div>
                <div class="api-nav-path">${escapeHtml(s.name)}</div>
              </div>
            </button>
          `).join('')}
        </div>
      </div>
    `);
  }

  els.apiNavTree.innerHTML = parts.join('');
  els.apiNavTree.querySelectorAll('[data-nav]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const navType = btn.dataset.nav;
      state.selectedType = navType;
      state.selectedId = btn.dataset.id || null;
      closeMobileSidebar();
      renderNav();
      if (navType === 'overview') renderOverview();
      else if (navType === 'endpoint') renderEndpoint(state.endpoints.find((e) => e.id === state.selectedId));
      else if (navType === 'schema') renderSchemaView(state.schemas.find((s) => s.name === state.selectedId));
    });
  });
}

function renderOverview() {
  const info = state.spec.info || {};
  const baseUrl = window.location.origin;

  els.apiContent.innerHTML = `
    <div class="endpoint-head-card">
      <div class="endpoint-title-line">
        <h1>${escapeHtml(info.title || '部门运维系统管理平台 API')}</h1>
        <span class="code-tag">OpenAPI ${escapeHtml(state.spec.openapi || '3.0.1')}</span>
        <span class="cat-badge">版本 ${escapeHtml(info.version || '1.0.0')}</span>
      </div>
      <p class="dossier-summary" style="margin-bottom:14px;">${escapeHtml(info.description || '')}</p>
      <div class="endpoint-url-bar">
        <div class="endpoint-url-text">
          <span class="cat-badge">当前服务根地址</span>
          <span>${escapeHtml(baseUrl)}</span>
        </div>
        <button class="copy-btn" id="btnCopyBaseUrl" type="button">复制根地址</button>
      </div>

      <div class="overview-grid">
        <div class="overview-stat">
          <div class="overview-stat-num">${state.tags.length}</div>
          <div class="overview-stat-label">业务功能模块</div>
        </div>
        <div class="overview-stat">
          <div class="overview-stat-num">${state.endpoints.length}</div>
          <div class="overview-stat-label">REST 接口总数</div>
        </div>
        <div class="overview-stat">
          <div class="overview-stat-num">${state.schemas.length}</div>
          <div class="overview-stat-label">数据结构模型</div>
        </div>
      </div>
    </div>

    <div class="dossier-section">
      <h2>统一返回格式与状态码说明</h2>
      <p class="muted-note" style="margin-bottom:12px;">所有 JSON 接口均采用统一包装结构返回，并配合标准 HTTP 状态码表达执行结果：</p>
      <pre class="response-pre" style="border-radius:8px;margin-bottom:14px;">{
  "code": 0,
  "message": "ok",
  "data": { ... }
}</pre>
      <table class="spec-table">
        <thead>
          <tr><th>HTTP 状态码</th><th>含义说明</th></tr>
        </thead>
        <tbody>
          <tr><td class="mono">200 / 201</td><td>请求成功 / 资源创建成功（<code>code = 0</code>）</td></tr>
          <tr><td class="mono">206</td><td>文件预览分片响应（视频拖动进度条 HTTP Range 播放）</td></tr>
          <tr><td class="mono">400</td><td>参数校验不通过、文件后缀不在白名单或链接格式不合法</td></tr>
          <tr><td class="mono">404</td><td>请求的分类、系统或附件资源不存在</td></tr>
          <tr><td class="mono">409</td><td>业务冲突（如名称/编码重复、删除仍含系统的分类、直接删除已绑定附件）</td></tr>
          <tr><td class="mono">413</td><td>上传文件超过单文件大小上限（默认 200MB）</td></tr>
        </tbody>
      </table>
    </div>

    <div class="dossier-section">
      <h2>全部接口清单（点击任意一行即可进入在线调试）</h2>
      <div class="table-wrap">
        <table class="spec-table">
          <thead>
            <tr>
              <th style="width:90px;">请求方式</th>
              <th style="width:28%;">接口路径</th>
              <th style="width:18%;">所属模块</th>
              <th>接口中文说明</th>
            </tr>
          </thead>
          <tbody>
            ${state.endpoints.map((ep) => `
              <tr style="cursor:pointer;" data-jump-ep="${escapeHtml(ep.id)}">
                <td><span class="method-badge method-${ep.method}">${ep.method}</span></td>
                <td class="mono">${escapeHtml(ep.path)}</td>
                <td><span class="cat-badge">${escapeHtml(ep.tag)}</span></td>
                <td>${escapeHtml(ep.summary)}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    </div>
  `;

  document.getElementById('btnCopyBaseUrl')?.addEventListener('click', () => copyToClipboard(baseUrl, '服务根地址'));
  els.apiContent.querySelectorAll('[data-jump-ep]').forEach((row) => {
    row.addEventListener('click', () => {
      state.selectedType = 'endpoint';
      state.selectedId = row.dataset.jumpEp;
      renderNav();
      renderEndpoint(state.endpoints.find((e) => e.id === state.selectedId));
      window.scrollTo({ top: 0, behavior: 'instant' });
    });
  });
}

function renderEndpoint(ep) {
  if (!ep) return;
  const fullUrl = `${window.location.origin}${ep.path}`;
  const jsonContent = ep.requestBody?.content?.['application/json'];
  const multipartContent = ep.requestBody?.content?.['multipart/form-data'];
  const jsonSchema = jsonContent ? resolveSchema(jsonContent.schema) : null;
  const initialJsonBody = jsonSchema ? JSON.stringify(buildSampleFromSchema(jsonContent.schema, 0), null, 2) : '';

  const paramTableHtml = ep.parameters.length
    ? `<table class="spec-table">
        <thead>
          <tr><th>参数名</th><th>参数位置</th><th>类型</th><th>是否必填</th><th>中文说明</th></tr>
        </thead>
        <tbody>
          ${ep.parameters.map((p) => {
            const pSchema = resolveSchema(p.schema);
            return `
              <tr>
                <td class="mono">${escapeHtml(p.name)}</td>
                <td>${escapeHtml(IN_CN[p.in] || p.in)}</td>
                <td class="mono">${escapeHtml(formatSchemaType(pSchema))}</td>
                <td><span class="req-pill ${p.required ? 'yes' : 'no'}">${p.required ? '必填' : '选填'}</span></td>
                <td>${escapeHtml(p.description || pSchema?.description || '-')}</td>
              </tr>
            `;
          }).join('')}
        </tbody>
      </table>`
    : '<p class="muted-note">此接口无路径或查询参数。</p>';

  const bodySpecHtml = jsonSchema
    ? renderSchemaFieldsTable(jsonSchema)
    : (multipartContent
      ? `<p class="muted-note">请求格式为 <code>multipart/form-data</code>：请通过下方文件选择器上传本地文件，并选择对应的资料类型 <code>bizType</code>。</p>`
      : '');

  const tryInputsHtml = ep.parameters.map((p) => {
    const pSchema = resolveSchema(p.schema);
    const enumVals = pSchema?.enum;
    const defaultVal = p.example ?? pSchema?.example ?? (p.in === 'path' ? '1' : '');
    if (enumVals && enumVals.length) {
      return `
        <div class="field" style="margin-bottom:0;">
          <label>${escapeHtml(p.name)}（${escapeHtml(IN_CN[p.in] || p.in)}${p.required ? '，必填' : ''}）</label>
          <select data-try-param="${escapeHtml(p.name)}" data-param-in="${escapeHtml(p.in)}">
            ${!p.required ? '<option value="">-- 不传（默认全部） --</option>' : ''}
            ${enumVals.map((v) => `<option value="${escapeHtml(v)}">${escapeHtml(v)}</option>`).join('')}
          </select>
        </div>
      `;
    }
    return `
      <div class="field" style="margin-bottom:0;">
        <label>${escapeHtml(p.name)}（${escapeHtml(IN_CN[p.in] || p.in)}${p.required ? '，必填' : ''}）</label>
        <input data-try-param="${escapeHtml(p.name)}" data-param-in="${escapeHtml(p.in)}" type="text"
               value="${escapeHtml(defaultVal)}" placeholder="${escapeHtml(p.description || '')}" />
      </div>
    `;
  }).join('');

  const tryMultipartHtml = multipartContent ? `
    <div class="try-grid">
      <div class="field" style="margin-bottom:0;">
        <label>选择上传文件（file，必填）</label>
        <input id="tryUploadFile" type="file" />
      </div>
    </div>
  ` : '';

  const tryJsonHtml = jsonSchema ? `
    <div class="field" style="margin-bottom:0;">
      <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:6px;">
        <label style="margin:0;">请求体 JSON（application/json）</label>
        <div style="display:flex;gap:6px;">
          <button id="btnFormatJson" class="btn btn-ghost btn-sm" type="button">格式化 JSON</button>
          <button id="btnResetJson" class="btn btn-ghost btn-sm" type="button">重置示例</button>
        </div>
      </div>
      <textarea id="tryJsonBody" class="json-editor">${escapeHtml(initialJsonBody)}</textarea>
    </div>
  ` : '';

  const responseListHtml = Object.entries(ep.responses || {}).map(([code, resp]) => {
    const respJson = resp.content?.['application/json']?.schema || resp.content?.['*/*']?.schema;
    const resolvedResp = respJson ? resolveSchema(respJson) : null;
    return `
      <div style="margin-bottom:12px;">
        <div style="display:flex;align-items:center;gap:8px;margin-bottom:6px;">
          <span class="status-badge ${code.startsWith('2') ? 'ok' : 'warn'}">${escapeHtml(code)}</span>
          <span style="font-size:13px;color:var(--ink-secondary);">${escapeHtml(resp.description === 'OK' ? '请求成功' : (resp.description || '响应结果'))}</span>
        </div>
        ${resolvedResp ? renderSchemaFieldsTable(resolvedResp) : ''}
      </div>
    `;
  }).join('');

  els.apiContent.innerHTML = `
    <div class="endpoint-head-card">
      <div class="endpoint-title-line">
        <span class="method-badge lg method-${ep.method}">${ep.method}</span>
        <h1>${escapeHtml(ep.summary)}</h1>
        <span class="cat-badge">${escapeHtml(ep.tag)}</span>
      </div>
      <div class="endpoint-url-bar">
        <div class="endpoint-url-text">
          <span style="color:var(--ink-secondary);font-family:var(--font-sans);font-size:12px;">${escapeHtml(METHOD_CN[ep.method] || ep.method)}</span>
          <span>${escapeHtml(ep.path)}</span>
        </div>
        <button class="copy-btn" id="btnCopyEpUrl" type="button">复制接口地址</button>
      </div>
    </div>

    <div class="dossier-section">
      <h2>在线调试</h2>
      ${ep.parameters.length ? `<div class="try-grid">${tryInputsHtml}</div>` : ''}
      ${tryMultipartHtml}
      ${tryJsonHtml}
      <div class="try-actions">
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button id="btnSendTry" class="btn btn-primary btn-sm" type="button">发送真实请求</button>
          <button id="btnCopyCurl" class="btn btn-secondary btn-sm" type="button">复制 curl 命令</button>
        </div>
        <span class="muted-note">提示：点击“发送真实请求”会直接调用当前运行中的后端服务</span>
      </div>
      <div id="tryResponseArea" class="hidden"></div>
    </div>

    <div class="dossier-section">
      <h2>路径与查询参数说明</h2>
      ${paramTableHtml}
    </div>

    ${bodySpecHtml ? `
      <div class="dossier-section">
        <h2>请求体字段说明</h2>
        ${bodySpecHtml}
      </div>
    ` : ''}

    <div class="dossier-section">
      <h2>响应结构说明</h2>
      ${responseListHtml || '<p class="muted-note">无结构化 JSON 响应（返回二进制文件流）。</p>'}
    </div>
  `;

  document.getElementById('btnCopyEpUrl')?.addEventListener('click', () => copyToClipboard(fullUrl, '接口地址'));

  document.getElementById('btnFormatJson')?.addEventListener('click', () => {
    const area = document.getElementById('tryJsonBody');
    try {
      area.value = JSON.stringify(JSON.parse(area.value), null, 2);
      showToast('已格式化 JSON');
    } catch {
      showToast('JSON 格式有误，请检查括号与引号', 'error');
    }
  });

  document.getElementById('btnResetJson')?.addEventListener('click', () => {
    const area = document.getElementById('tryJsonBody');
    if (area) area.value = initialJsonBody;
  });

  document.getElementById('btnCopyCurl')?.addEventListener('click', () => {
    const built = buildTryRequest(ep, Boolean(multipartContent), Boolean(jsonSchema));
    if (!built.ok) return showToast(built.error, 'error');
    const lines = [`curl -X ${ep.method} "${window.location.origin}${built.url}"`];
    if (built.isMultipart) {
      lines.push(`  -F "file=@./你的本地文件"`);
    } else if (built.jsonText) {
      lines.push(`  -H "Content-Type: application/json"`);
      lines.push(`  -d '${built.jsonText.replace(/'/g, "'\\''")}'`);
    }
    copyToClipboard(lines.join(' \\\n'), 'curl 命令');
  });

  document.getElementById('btnSendTry')?.addEventListener('click', async () => {
    await executeTryRequest(ep, Boolean(multipartContent), Boolean(jsonSchema));
  });
}

function buildTryRequest(ep, isMultipart, hasJsonBody) {
  let urlPath = ep.path;
  const query = new URLSearchParams();

  for (const input of els.apiContent.querySelectorAll('[data-try-param]')) {
    const name = input.dataset.tryParam;
    const where = input.dataset.paramIn;
    const val = input.value.trim();
    if (where === 'path') {
      if (!val) return { ok: false, error: `请填写路径参数 ${name}` };
      urlPath = urlPath.replace(`{${name}}`, encodeURIComponent(val));
    } else if (where === 'query' && val !== '') {
      query.set(name, val);
    }
  }

  const qs = query.toString();
  const url = `${urlPath}${qs ? '?' + qs : ''}`;

  if (isMultipart) {
    const fileInput = document.getElementById('tryUploadFile');
    const file = fileInput?.files?.[0] || null;
    return { ok: true, url, isMultipart: true, file };
  }

  let jsonText = null;
  if (hasJsonBody) {
    jsonText = document.getElementById('tryJsonBody')?.value?.trim() || '';
    try {
      JSON.parse(jsonText);
    } catch {
      return { ok: false, error: '请求体 JSON 格式不正确，请修正后再发送' };
    }
  }
  return { ok: true, url, isMultipart: false, jsonText };
}

async function executeTryRequest(ep, isMultipart, hasJsonBody) {
  const built = buildTryRequest(ep, isMultipart, hasJsonBody);
  if (!built.ok) {
    showToast(built.error, 'error');
    return;
  }
  if (isMultipart && !built.file) {
    showToast('请先选择要上传的本地文件', 'error');
    return;
  }

  const btn = document.getElementById('btnSendTry');
  const area = document.getElementById('tryResponseArea');
  btn.disabled = true;
  btn.textContent = '请求中...';

  const fetchOpts = { method: ep.method, headers: {} };
  if (isMultipart) {
    const fd = new FormData();
    fd.append('file', built.file);
    fetchOpts.body = fd;
  } else if (built.jsonText) {
    fetchOpts.headers['Content-Type'] = 'application/json';
    fetchOpts.body = built.jsonText;
  }

  const start = performance.now();
  try {
    const res = await fetch(built.url, fetchOpts);
    const elapsed = Math.round(performance.now() - start);
    const contentType = (res.headers.get('content-type') || '').toLowerCase();
    const statusClass = res.status < 300 ? 'ok' : (res.status < 500 ? 'warn' : 'err');

    let bodyHtml = '';
    if (contentType.includes('application/json')) {
      const rawText = await res.text();
      let formatted = rawText;
      try {
        formatted = JSON.stringify(JSON.parse(rawText), null, 2);
      } catch { /* keep raw */ }
      bodyHtml = `<pre class="response-pre">${escapeHtml(formatted)}</pre>`;
    } else if (contentType.startsWith('image/')) {
      const blob = await res.blob();
      const objUrl = URL.createObjectURL(blob);
      bodyHtml = `<div class="response-media"><img src="${objUrl}" alt="图片预览" style="max-width:100%;max-height:360px;background:#fff;border:1px solid var(--border-hairline);border-radius:6px;" /></div>`;
    } else if (contentType.startsWith('video/')) {
      const blob = await res.blob();
      const objUrl = URL.createObjectURL(blob);
      bodyHtml = `<div class="response-media"><video class="video-player" controls src="${objUrl}"></video></div>`;
    } else {
      const blob = await res.blob();
      const objUrl = URL.createObjectURL(blob);
      bodyHtml = `<div class="response-media">
        <p style="margin:0 0 10px;">返回二进制文件流（类型：<code>${escapeHtml(contentType || 'application/octet-stream')}</code>，大小：${formatBytes(blob.size)}）</p>
        <a class="btn btn-primary btn-sm" href="${objUrl}" download="api-response-file">点击保存文件</a>
      </div>`;
    }

    area.className = 'response-box';
    area.innerHTML = `
      <div class="response-head">
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
          <span class="status-badge ${statusClass}">HTTP ${res.status}</span>
          <span class="mono">${escapeHtml(ep.method)} ${escapeHtml(built.url)}</span>
        </div>
        <span style="color:var(--ink-secondary);">耗时 ${elapsed} ms</span>
      </div>
      ${bodyHtml}
    `;
    if (ep.path.startsWith('/api/v1/auth/')) {
      refreshAuthStatus();
    }
  } catch (err) {
    area.className = 'response-box';
    area.innerHTML = `
      <div class="response-head"><span class="status-badge err">请求失败</span></div>
      <pre class="response-pre">${escapeHtml(err.message)}</pre>
    `;
  } finally {
    btn.disabled = false;
    btn.textContent = '发送真实请求';
  }
}

function renderSchemaView(item) {
  if (!item) return;
  els.apiContent.innerHTML = `
    <div class="endpoint-head-card">
      <div class="endpoint-title-line">
        <h1>${escapeHtml(item.description || item.name)}</h1>
        <span class="code-tag">${escapeHtml(item.name)}</span>
      </div>
      <p class="muted-note">对应后端 DTO 数据结构，以下字段名与类型直接同步自当前服务 OpenAPI 规范。</p>
    </div>
    <div class="dossier-section">
      <h2>字段清单</h2>
      ${renderSchemaFieldsTable(item.schema)}
    </div>
  `;
}

function renderSchemaFieldsTable(schema) {
  const resolved = resolveSchema(schema);
  if (!resolved || !resolved.properties) {
    return `<p class="muted-note">数据类型：<code>${escapeHtml(formatSchemaType(resolved))}</code></p>`;
  }
  const reqSet = new Set(resolved.required || []);
  const rows = Object.entries(resolved.properties).map(([name, rawProp]) => {
    const prop = resolveSchema(rawProp);
    const refName = extractRefName(rawProp) || extractRefName(rawProp?.items);
    const typeLabel = formatSchemaType(rawProp);
    const desc = rawProp.description || prop?.description || '-';
    const enumHint = prop?.enum ? `（可选值：${prop.enum.join(' / ')}）` : '';
    return `
      <tr>
        <td class="mono">${escapeHtml(name)}</td>
        <td class="mono">${refName
          ? `<button class="link-btn" data-jump-schema="${escapeHtml(refName)}" type="button">${escapeHtml(typeLabel)}</button>`
          : escapeHtml(typeLabel)}</td>
        <td><span class="req-pill ${reqSet.has(name) ? 'yes' : 'no'}">${reqSet.has(name) ? '必填' : '选填'}</span></td>
        <td>${escapeHtml(desc)}${escapeHtml(enumHint)}</td>
      </tr>
    `;
  }).join('');

  setTimeout(() => {
    els.apiContent.querySelectorAll('[data-jump-schema]').forEach((btn) => {
      if (btn.dataset.bound) return;
      btn.dataset.bound = '1';
      btn.addEventListener('click', () => {
        const target = state.schemas.find((s) => s.name === btn.dataset.jumpSchema);
        if (!target) return;
        state.selectedType = 'schema';
        state.selectedId = target.name;
        renderNav();
        renderSchemaView(target);
      });
    });
  }, 0);

  return `
    <div class="table-wrap">
      <table class="spec-table">
        <thead>
          <tr><th style="width:22%;">字段名</th><th style="width:24%;">数据类型</th><th style="width:10%;">必填</th><th>中文说明</th></tr>
        </thead>
        <tbody>${rows}</tbody>
      </table>
    </div>
  `;
}

function extractRefName(schema) {
  if (!schema || !schema.$ref) return null;
  const parts = schema.$ref.split('/');
  return parts[parts.length - 1];
}

function resolveSchema(schema) {
  if (!schema) return null;
  if (schema.$ref) {
    const name = extractRefName(schema);
    return state.spec?.components?.schemas?.[name] || schema;
  }
  return schema;
}

function formatSchemaType(rawSchema) {
  if (!rawSchema) return 'object';
  const ref = extractRefName(rawSchema);
  if (ref) return ref;
  if (rawSchema.type === 'array') {
    return `List<${formatSchemaType(rawSchema.items)}>`;
  }
  if (rawSchema.format) {
    return `${rawSchema.type} (${rawSchema.format})`;
  }
  return rawSchema.type || 'object';
}

function buildSampleFromSchema(rawSchema, depth) {
  if (!rawSchema || depth > 4) return null;
  if (rawSchema.example !== undefined) return rawSchema.example;

  const schema = resolveSchema(rawSchema);
  if (!schema) return null;
  if (schema.example !== undefined) return schema.example;
  if (schema.enum && schema.enum.length) return schema.enum[0];

  if (schema.type === 'array') {
    const item = buildSampleFromSchema(schema.items, depth + 1);
    return item === null ? [] : [item];
  }

  if (schema.type === 'object' || schema.properties) {
    const obj = {};
    for (const [key, prop] of Object.entries(schema.properties || {})) {
      if (key === 'id' && depth > 0) continue;
      if (key === 'promoVideoUrl' || key === 'promoVideoFileId' || key === 'accessUrl' || key === 'repoUrl') {
        obj[key] = null;
        continue;
      }
      if (key === 'pptFileIds' || key === 'architectureFileIds') {
        obj[key] = [];
        continue;
      }
      obj[key] = buildSampleFromSchema(prop, depth + 1);
    }
    return obj;
  }

  if (schema.type === 'integer' || schema.type === 'number') return 1;
  if (schema.type === 'boolean') return true;
  return '';
}

init();
