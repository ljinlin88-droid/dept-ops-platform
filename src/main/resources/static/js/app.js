import { api } from './api.js?v=20261204';
import { initSciFiBackground } from './scifi-bg.js?v=20261204';
import {
  escapeHtml,
  isSafeHttpUrl,
  formatBytes,
  formatDateTime,
  statusLabel,
  isImageAttachment,
  showToast,
  copyToClipboard
} from './utils.js?v=20261204';

initSciFiBackground('scifiBgCanvas', { mode: 'app' });

const state = {
  currentUser: null,
  forcePasswordChange: false,
  users: [],
  categories: [],
  systems: [],
  selectedCategoryId: null,
  selectedStatus: '',
  keyword: '',
  currentDetail: null,
  editingSystemId: null,
  editingSystemVersion: null,
  drawerMedia: {
    promoVideoFile: null,
    pptFiles: [],
    architectureFiles: []
  },
  sessionUploadedIds: new Set(),
  activeUploadXhrs: new Set(),
  lightboxZoom: 1,
  confirmAction: null
};

const els = {
  appShell: document.getElementById('appShell'),
  sidebar: document.getElementById('sidebar'),
  sidebarBackdrop: document.getElementById('sidebarBackdrop'),
  sidebarRoleHint: document.getElementById('sidebarRoleHint'),
  btnToggleSidebar: document.getElementById('btnToggleSidebar'),
  globalSearchInput: document.getElementById('globalSearchInput'),
  btnCreateSystem: document.getElementById('btnCreateSystem'),
  btnManageUsers: document.getElementById('btnManageUsers'),
  btnManageCategories: document.getElementById('btnManageCategories'),
  currentUserName: document.getElementById('currentUserName'),
  currentUserRoleBadge: document.getElementById('currentUserRoleBadge'),
  btnChangePwd: document.getElementById('btnChangePwd'),
  btnLogout: document.getElementById('btnLogout'),
  categoryNav: document.getElementById('categoryNav'),
  listView: document.getElementById('listView'),
  detailView: document.getElementById('detailView'),
  currentCategoryTitle: document.getElementById('currentCategoryTitle'),
  currentCategoryDesc: document.getElementById('currentCategoryDesc'),
  ledgerMetrics: document.getElementById('ledgerMetrics'),
  statusFilters: document.getElementById('statusFilters'),
  resultCountText: document.getElementById('resultCountText'),
  systemTableBody: document.getElementById('systemTableBody'),
  emptyState: document.getElementById('emptyState'),

  drawerOverlay: document.getElementById('systemDrawerOverlay'),
  drawerTitle: document.getElementById('drawerTitle'),
  btnCloseDrawer: document.getElementById('btnCloseDrawer'),
  btnCancelDrawer: document.getElementById('btnCancelDrawer'),
  btnSaveSystem: document.getElementById('btnSaveSystem'),
  systemForm: document.getElementById('systemForm'),
  formErrorBanner: document.getElementById('formErrorBanner'),
  fCategoryId: document.getElementById('fCategoryId'),
  deploymentRows: document.getElementById('deploymentRows'),
  btnAddDeployment: document.getElementById('btnAddDeployment'),

  videoLinkPanel: document.getElementById('videoLinkPanel'),
  videoUploadPanel: document.getElementById('videoUploadPanel'),
  videoFileInput: document.getElementById('videoFileInput'),
  btnTriggerVideoUpload: document.getElementById('btnTriggerVideoUpload'),
  videoUploadProgress: document.getElementById('videoUploadProgress'),
  uploadedVideoItem: document.getElementById('uploadedVideoItem'),

  archFileInput: document.getElementById('archFileInput'),
  btnTriggerArchUpload: document.getElementById('btnTriggerArchUpload'),
  archUploadProgress: document.getElementById('archUploadProgress'),
  uploadedArchList: document.getElementById('uploadedArchList'),

  pptFileInput: document.getElementById('pptFileInput'),
  btnTriggerPptUpload: document.getElementById('btnTriggerPptUpload'),
  pptUploadProgress: document.getElementById('pptUploadProgress'),
  uploadedPptList: document.getElementById('uploadedPptList'),

  categoryModalOverlay: document.getElementById('categoryModalOverlay'),
  btnCloseCatModal: document.getElementById('btnCloseCatModal'),
  catErrorBanner: document.getElementById('catErrorBanner'),
  categoryForm: document.getElementById('categoryForm'),
  catEditId: document.getElementById('catEditId'),
  catNameInput: document.getElementById('catNameInput'),
  catCodeInput: document.getElementById('catCodeInput'),
  catSortInput: document.getElementById('catSortInput'),
  catDescInput: document.getElementById('catDescInput'),
  btnSaveCategory: document.getElementById('btnSaveCategory'),
  btnResetCatForm: document.getElementById('btnResetCatForm'),
  categoryManageList: document.getElementById('categoryManageList'),

  userModalOverlay: document.getElementById('userModalOverlay'),
  btnCloseUserModal: document.getElementById('btnCloseUserModal'),
  userErrorBanner: document.getElementById('userErrorBanner'),
  userForm: document.getElementById('userForm'),
  userEditId: document.getElementById('userEditId'),
  userUsernameInput: document.getElementById('userUsernameInput'),
  userDisplayNameInput: document.getElementById('userDisplayNameInput'),
  userRoleSelect: document.getElementById('userRoleSelect'),
  userPasswordInput: document.getElementById('userPasswordInput'),
  userEnabledCheckbox: document.getElementById('userEnabledCheckbox'),
  btnSaveUser: document.getElementById('btnSaveUser'),
  btnResetUserForm: document.getElementById('btnResetUserForm'),
  userManageList: document.getElementById('userManageList'),

  pwdModalOverlay: document.getElementById('pwdModalOverlay'),
  pwdForceNotice: document.getElementById('pwdForceNotice'),
  btnClosePwdModal: document.getElementById('btnClosePwdModal'),
  btnCancelPwdModal: document.getElementById('btnCancelPwdModal'),
  btnForceLogout: document.getElementById('btnForceLogout'),
  pwdForm: document.getElementById('pwdForm'),
  pwdErrorBanner: document.getElementById('pwdErrorBanner'),
  oldPwdInput: document.getElementById('oldPwdInput'),
  newPwdInput: document.getElementById('newPwdInput'),
  confirmPwdInput: document.getElementById('confirmPwdInput'),

  confirmOverlay: document.getElementById('confirmOverlay'),
  confirmTitle: document.getElementById('confirmTitle'),
  confirmMessage: document.getElementById('confirmMessage'),
  btnConfirmCancel: document.getElementById('btnConfirmCancel'),
  btnConfirmOk: document.getElementById('btnConfirmOk'),

  lightboxOverlay: document.getElementById('lightboxOverlay'),
  lightboxTitle: document.getElementById('lightboxTitle'),
  lightboxImg: document.getElementById('lightboxImg'),
  lightboxDownload: document.getElementById('lightboxDownload'),
  btnZoomIn: document.getElementById('btnZoomIn'),
  btnZoomOut: document.getElementById('btnZoomOut'),
  btnZoomReset: document.getElementById('btnZoomReset'),
  btnCloseLightbox: document.getElementById('btnCloseLightbox')
};

let searchTimer = null;

function canWrite() {
  return Boolean(state.currentUser?.canWriteBusiness);
}

function canManageUsers() {
  return Boolean(state.currentUser?.canManageUsers);
}

function roleShortLabel(role) {
  switch (role) {
    case 'BOSS': return 'Boss';
    case 'ADMIN': return '管理员';
    case 'STAFF': return '员工 · 只读';
    default: return role || '';
  }
}

async function init() {
  try {
    state.currentUser = await api.me();
  } catch {
    window.location.replace('/login.html');
    return;
  }

  applyRolePermissions();
  els.appShell.classList.remove('hidden');
  bindEvents();
  if (state.currentUser.mustChangePassword) {
    openPwdModal(true);
    return;
  }
  await refreshAll();
}

function applyRolePermissions() {
  const u = state.currentUser;
  els.currentUserName.textContent = u.displayName || u.username;
  els.currentUserName.title = `${u.displayName} (${u.username})`;
  els.currentUserRoleBadge.textContent = roleShortLabel(u.role);
  els.currentUserRoleBadge.className = `role-chip role-${u.role}`;

  els.btnManageUsers.classList.toggle('hidden', !canManageUsers());
  els.btnCreateSystem.classList.toggle('hidden', !canWrite());
  els.btnManageCategories.classList.toggle('hidden', !canWrite());

  if (!canWrite()) {
    els.sidebarRoleHint.textContent = '当前为普通员工只读账号：可按分类浏览、搜索系统、复制部署命令、播放宣传视频及下载汇报 PPT 与架构图。';
  } else if (canManageUsers()) {
    els.sidebarRoleHint.textContent = '当前为 Boss 超级管理员：拥有全部台账增删改查权限，并可在顶部“账号权限”中维护管理员和员工账号。';
  } else {
    els.sidebarRoleHint.textContent = '当前为运维管理员：可录入、编辑、删除被管系统、维护分类与上传交接资料。';
  }
}

function bindEvents() {
  // Mobile sidebar
  els.btnToggleSidebar.addEventListener('click', toggleMobileSidebar);
  els.sidebarBackdrop.addEventListener('click', closeMobileSidebar);

  // Global search
  els.globalSearchInput.addEventListener('input', () => {
    window.clearTimeout(searchTimer);
    searchTimer = window.setTimeout(async () => {
      state.keyword = els.globalSearchInput.value.trim();
      showListView();
      await loadSystems();
    }, 240);
  });

  // Status filter
  els.statusFilters.addEventListener('click', async (e) => {
    const btn = e.target.closest('.seg-btn');
    if (!btn) return;
    state.selectedStatus = btn.dataset.status || '';
    els.statusFilters.querySelectorAll('.seg-btn').forEach((b) => {
      b.classList.toggle('active', b === btn);
    });
    await loadSystems();
  });

  // Primary create CTA
  els.btnCreateSystem.addEventListener('click', () => openSystemDrawer(null));

  // Auth & User Management controls
  els.btnLogout.addEventListener('click', async () => {
    try {
      await api.logout();
    } finally {
      window.location.replace('/login.html');
    }
  });
  els.btnChangePwd.addEventListener('click', () => openPwdModal(false));
  els.btnForceLogout.addEventListener('click', async () => {
    try {
      await api.logout();
    } finally {
      window.location.replace('/login.html');
    }
  });
  els.btnClosePwdModal.addEventListener('click', closePwdModal);
  els.btnCancelPwdModal.addEventListener('click', closePwdModal);
  els.pwdModalOverlay.addEventListener('click', (e) => {
    if (e.target === els.pwdModalOverlay) closePwdModal();
  });
  els.pwdForm.addEventListener('submit', handleChangePassword);

  els.btnManageUsers.addEventListener('click', openUserModal);
  els.btnCloseUserModal.addEventListener('click', closeUserModal);
  els.userModalOverlay.addEventListener('click', (e) => {
    if (e.target === els.userModalOverlay) closeUserModal();
  });
  els.userForm.addEventListener('submit', handleSaveUser);
  els.btnResetUserForm.addEventListener('click', resetUserForm);

  // Drawer actions
  els.btnCloseDrawer.addEventListener('click', () => closeSystemDrawer(true));
  els.btnCancelDrawer.addEventListener('click', () => closeSystemDrawer(true));
  els.drawerOverlay.addEventListener('click', (e) => {
    if (e.target === els.drawerOverlay) closeSystemDrawer(true);
  });
  els.btnAddDeployment.addEventListener('click', () => {
    addDeploymentRow();
  });
  els.systemForm.addEventListener('submit', handleSaveSystem);

  // Promo video mode radios
  els.systemForm.querySelectorAll('input[name="promoVideoType"]').forEach((radio) => {
    radio.addEventListener('change', updateVideoPanels);
  });

  // Upload triggers
  els.btnTriggerVideoUpload.addEventListener('click', () => els.videoFileInput.click());
  els.videoFileInput.addEventListener('change', handleVideoFileSelect);

  els.btnTriggerArchUpload.addEventListener('click', () => els.archFileInput.click());
  els.archFileInput.addEventListener('change', (e) => handleMultiFileUpload(e, 'ARCHITECTURE'));

  els.btnTriggerPptUpload.addEventListener('click', () => els.pptFileInput.click());
  els.pptFileInput.addEventListener('change', (e) => handleMultiFileUpload(e, 'PPT'));

  // Category modal
  els.btnManageCategories.addEventListener('click', openCategoryModal);
  els.btnCloseCatModal.addEventListener('click', closeCategoryModal);
  els.categoryModalOverlay.addEventListener('click', (e) => {
    if (e.target === els.categoryModalOverlay) closeCategoryModal();
  });
  els.categoryForm.addEventListener('submit', handleSaveCategory);
  els.btnResetCatForm.addEventListener('click', resetCategoryForm);

  // Confirm modal
  els.btnConfirmCancel.addEventListener('click', closeConfirm);
  els.btnConfirmOk.addEventListener('click', async () => {
    const fn = state.confirmAction;
    closeConfirm();
    if (typeof fn === 'function') await fn();
  });

  // Lightbox
  els.btnCloseLightbox.addEventListener('click', closeLightbox);
  els.lightboxOverlay.addEventListener('click', (e) => {
    if (e.target === els.lightboxOverlay) closeLightbox();
  });
  els.btnZoomIn.addEventListener('click', () => setLightboxZoom(state.lightboxZoom + 0.25));
  els.btnZoomOut.addEventListener('click', () => setLightboxZoom(state.lightboxZoom - 0.25));
  els.btnZoomReset.addEventListener('click', () => setLightboxZoom(1));

  // Global ESC key
  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') return;
    if (!els.lightboxOverlay.classList.contains('hidden')) return closeLightbox();
    if (!els.confirmOverlay.classList.contains('hidden')) return closeConfirm();
    if (!els.pwdModalOverlay.classList.contains('hidden')) return closePwdModal();
    if (!els.userModalOverlay.classList.contains('hidden')) return closeUserModal();
    if (!els.categoryModalOverlay.classList.contains('hidden')) return closeCategoryModal();
    if (!els.drawerOverlay.classList.contains('hidden')) return closeSystemDrawer(true);
  });
}

function toggleMobileSidebar() {
  const open = els.sidebar.classList.toggle('open');
  els.sidebarBackdrop.classList.toggle('hidden', !open);
}

function closeMobileSidebar() {
  els.sidebar.classList.remove('open');
  els.sidebarBackdrop.classList.add('hidden');
}

async function refreshAll() {
  await loadCategories();
  await loadSystems();
}

async function loadCategories() {
  try {
    state.categories = await api.listCategories();
    if (state.selectedCategoryId !== null && !state.categories.some((c) => c.id === state.selectedCategoryId)) {
      state.selectedCategoryId = null;
    }
    renderCategoryNav();
    renderCategoryManageList();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function loadSystems() {
  try {
    state.systems = await api.listSystems({
      categoryId: state.selectedCategoryId,
      status: state.selectedStatus,
      keyword: state.keyword
    });
    renderListHeader();
    renderSystemTable();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderCategoryNav() {
  const totalCount = state.categories.reduce((sum, c) => sum + Number(c.systemCount || 0), 0);
  const items = [
    `
    <button class="cat-nav-item ${state.selectedCategoryId === null ? 'active' : ''}" data-cat-id="" type="button">
      <span class="cat-nav-name">全部运维系统</span>
      <span class="cat-nav-count">${totalCount}</span>
    </button>
    `
  ];

  for (const cat of state.categories) {
    const active = state.selectedCategoryId === cat.id;
    items.push(`
      <button class="cat-nav-item ${active ? 'active' : ''}" data-cat-id="${cat.id}" type="button" title="${escapeHtml(cat.description || cat.name)}">
        <span class="cat-nav-name">${escapeHtml(cat.name)}</span>
        <span class="cat-nav-count">${cat.systemCount}</span>
      </button>
    `);
  }

  els.categoryNav.innerHTML = items.join('');
  els.categoryNav.querySelectorAll('.cat-nav-item').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const raw = btn.dataset.catId;
      state.selectedCategoryId = raw ? Number(raw) : null;
      closeMobileSidebar();
      showListView();
      renderCategoryNav();
      await loadSystems();
    });
  });
}

function renderListHeader() {
  const activeCat = state.categories.find((c) => c.id === state.selectedCategoryId);
  els.currentCategoryTitle.textContent = activeCat ? activeCat.name : '全部运维系统';
  els.currentCategoryDesc.textContent = activeCat?.description
    || '集中展示人工智能事业部所有长期运维系统台账、服务器部署与交接文档';

  const runningCount = state.systems.filter((s) => s.status === 'RUNNING').length;
  const serverNodes = state.systems.reduce((sum, s) => sum + Number(s.serverCount || 0), 0);

  els.ledgerMetrics.innerHTML = `
    <div class="metric-chip"><span class="metric-chip-val">${state.systems.length}</span><span class="metric-chip-lbl">套系统</span></div>
    <div class="metric-chip"><span class="metric-chip-val">${runningCount}</span><span class="metric-chip-lbl">运行中</span></div>
    <div class="metric-chip"><span class="metric-chip-val">${serverNodes}</span><span class="metric-chip-lbl">部署节点</span></div>
  `;

  const filterHints = [];
  if (state.selectedStatus) filterHints.push(`状态：${statusLabel(state.selectedStatus)}`);
  if (state.keyword) filterHints.push(`关键词：“${state.keyword}”`);
  els.resultCountText.textContent = filterHints.length > 0
    ? `筛选结果：共 ${state.systems.length} 项（${filterHints.join(' / ')}）`
    : `共 ${state.systems.length} 套被管系统`;
}

function renderSystemTable() {
  if (!state.systems.length) {
    els.systemTableBody.innerHTML = '';
    els.emptyState.classList.remove('hidden');
    const isFiltered = Boolean(state.keyword || state.selectedStatus || state.selectedCategoryId);
    els.emptyState.innerHTML = isFiltered
      ? `<h3>没有匹配的系统记录</h3><p>当前筛选条件下未找到结果，你可以清空筛选条件重试。</p><button class="btn btn-secondary btn-sm" id="btnResetFilters" type="button">重置筛选</button>`
      : (canWrite()
        ? `<h3>暂未录入任何运维系统</h3><p>点击右上角“录入系统”添加第一套长期运维系统的档案与部署信息。</p><button class="btn btn-primary btn-sm" id="btnEmptyCreate" type="button">立即录入系统</button>`
        : `<h3>暂未录入任何运维系统</h3><p>管理员录入部门运维系统后，可在此集中查阅与下载交接资料。</p>`);

    document.getElementById('btnResetFilters')?.addEventListener('click', async () => {
      state.selectedCategoryId = null;
      state.selectedStatus = '';
      state.keyword = '';
      els.globalSearchInput.value = '';
      els.statusFilters.querySelectorAll('.seg-btn').forEach((b) => b.classList.toggle('active', !b.dataset.status));
      renderCategoryNav();
      await loadSystems();
    });
    document.getElementById('btnEmptyCreate')?.addEventListener('click', () => openSystemDrawer(null));
    return;
  }

  els.emptyState.classList.add('hidden');
  els.systemTableBody.innerHTML = state.systems.map((sys) => `
    <tr data-sys-id="${sys.id}">
      <td>
        <div class="sys-cell-title">${escapeHtml(sys.name)}</div>
        <div class="sys-cell-meta">
          <span class="code-tag">${escapeHtml(sys.systemCode)}</span>
          ${sys.summary ? `<span>${escapeHtml(sys.summary)}</span>` : ''}
        </div>
      </td>
      <td><span class="cat-badge">${escapeHtml(sys.categoryName)}</span></td>
      <td><span class="status-pill status-${escapeHtml(sys.status)}">${escapeHtml(statusLabel(sys.status))}</span></td>
      <td>
        <div class="owner-stack">
          <div><span class="owner-label">开发</span>${escapeHtml(sys.devOwner)}</div>
          <div><span class="owner-label">运维</span>${escapeHtml(sys.opsOwner)}</div>
        </div>
      </td>
      <td>
        ${sys.serverCount > 0
          ? `<div class="mono">${escapeHtml(sys.primaryIp || '-')}</div><div style="font-size:12px;color:var(--ink-muted);">共 ${sys.serverCount} 个节点</div>`
          : '<span style="color:var(--ink-muted);font-size:12.5px;">未录入部署</span>'}
      </td>
      <td>
        <div class="material-dots">
          <span class="mat-tag ${sys.hasVideo ? 'ready' : ''}">视频</span>
          <span class="mat-tag ${sys.pptCount > 0 ? 'ready' : ''}">PPT${sys.pptCount > 1 ? `(${sys.pptCount})` : ''}</span>
          <span class="mat-tag ${sys.architectureCount > 0 ? 'ready' : ''}">架构图${sys.architectureCount > 1 ? `(${sys.architectureCount})` : ''}</span>
        </div>
      </td>
      <td onclick="event.stopPropagation()">
        <div class="row-actions">
          <button class="btn btn-ghost btn-sm" data-action="view" data-id="${sys.id}" type="button">查看</button>
          ${canWrite() ? `
            <button class="btn btn-ghost btn-sm" data-action="edit" data-id="${sys.id}" type="button">编辑</button>
            <button class="btn btn-danger-ghost btn-sm" data-action="delete" data-id="${sys.id}" data-name="${escapeHtml(sys.name)}" type="button">删除</button>
          ` : ''}
        </div>
      </td>
    </tr>
  `).join('');

  els.systemTableBody.querySelectorAll('tr[data-sys-id]').forEach((row) => {
    row.addEventListener('click', () => openSystemDetail(Number(row.dataset.sysId)));
  });

  els.systemTableBody.querySelectorAll('button[data-action]').forEach((btn) => {
    btn.addEventListener('click', async (e) => {
      e.stopPropagation();
      const id = Number(btn.dataset.id);
      const action = btn.dataset.action;
      if (action === 'view') await openSystemDetail(id);
      if (action === 'edit') await openSystemDrawer(id);
      if (action === 'delete') promptDeleteSystem(id, btn.dataset.name);
    });
  });
}

function showListView() {
  state.currentDetail = null;
  els.detailView.classList.add('hidden');
  els.listView.classList.remove('hidden');
}

async function openSystemDetail(id) {
  try {
    const detail = await api.getSystem(id);
    state.currentDetail = detail;
    renderDetailView(detail);
    els.listView.classList.add('hidden');
    els.detailView.classList.remove('hidden');
    window.scrollTo({ top: 0, behavior: 'instant' });
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderDetailView(sys) {
  const deploymentsHtml = sys.deployments?.length
    ? `<div class="deployment-list">${sys.deployments.map((d) => `
        <div class="deployment-card">
          <div class="deployment-card-head">
            <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap;">
              <span class="env-badge">${escapeHtml(d.envName)}</span>
              <span class="mono" style="font-weight:600;">${escapeHtml(d.serverIp)}${d.serverPort ? `:${escapeHtml(d.serverPort)}` : ''}</span>
            </div>
            <button class="copy-btn" data-copy="${escapeHtml(d.serverIp)}" data-copy-label="服务器 IP" type="button">复制 IP</button>
          </div>
          <div class="deployment-card-body">
            <div class="kv-block">
              <div class="kv-label">服务器配置</div>
              <div>${escapeHtml(d.serverSpec)}</div>
            </div>
            <div class="kv-block">
              <div class="kv-label">部署路径</div>
              <div class="code-copy-box">
                <span>${escapeHtml(d.deployPath)}</span>
                <button class="copy-btn" data-copy="${escapeHtml(d.deployPath)}" data-copy-label="部署路径" type="button">复制</button>
              </div>
            </div>
            <div class="kv-block full-span">
              <div class="kv-label">启动方式 / 命令</div>
              <div class="code-copy-box">
                <span>${escapeHtml(d.startCommand)}</span>
                <button class="copy-btn" data-copy="${escapeHtml(d.startCommand)}" data-copy-label="启动命令" type="button">复制命令</button>
              </div>
            </div>
            ${d.deployNotes ? `
              <div class="kv-block full-span">
                <div class="kv-label">补充部署说明</div>
                <div style="color:var(--ink-secondary);white-space:pre-wrap;">${escapeHtml(d.deployNotes)}</div>
              </div>
            ` : ''}
          </div>
        </div>
      `).join('')}</div>`
    : '<p class="muted-note">暂未录入服务器与部署信息，点击右上角“编辑档案”补充。</p>';

  const archHtml = sys.architectureFiles?.length
    ? `<div class="arch-grid">${sys.architectureFiles.map((att) => `
        <div class="arch-card">
          ${isImageAttachment(att)
            ? `<div class="arch-thumb" data-lightbox-src="${escapeHtml(att.previewUrl)}" data-lightbox-name="${escapeHtml(att.originalName)}" data-lightbox-dl="${escapeHtml(att.downloadUrl)}" title="点击放大查看">
                 <img src="${escapeHtml(att.previewUrl)}" alt="${escapeHtml(att.originalName)}" loading="lazy" />
               </div>`
            : `<div class="arch-thumb" style="cursor:default;flex-direction:column;gap:8px;">
                 <span class="code-tag">PDF 文档</span>
                 <a class="btn btn-secondary btn-sm" href="${escapeHtml(att.previewUrl)}" target="_blank" rel="noopener">新窗口预览</a>
               </div>`
          }
          <div class="arch-card-foot">
            <span class="arch-name" title="${escapeHtml(att.originalName)}">${escapeHtml(att.originalName)}</span>
            <a class="btn btn-ghost btn-sm" href="${escapeHtml(att.downloadUrl)}" download>下载</a>
          </div>
        </div>
      `).join('')}</div>`
    : '<p class="muted-note">暂未上传系统架构图。</p>';

  let videoHtml = '<p class="muted-note">暂未配置宣传视频。</p>';
  if (sys.promoVideoType === 'UPLOAD' && sys.promoVideoFile) {
    const vf = sys.promoVideoFile;
    videoHtml = `
      <div>
        <video class="video-player" controls preload="metadata" src="${escapeHtml(vf.previewUrl)}">
          当前浏览器不支持内嵌视频播放，请点击下方下载查看。
        </video>
        <div style="margin-top:10px;display:flex;align-items:center;gap:12px;flex-wrap:wrap;">
          <span style="font-weight:500;">${escapeHtml(vf.originalName)}</span>
          <span class="muted-note">${formatBytes(vf.fileSize)}</span>
          <a class="btn btn-secondary btn-sm" href="${escapeHtml(vf.downloadUrl)}" download>下载视频</a>
        </div>
      </div>
    `;
  } else if (sys.promoVideoType === 'LINK' && isSafeHttpUrl(sys.promoVideoUrl)) {
    videoHtml = `
      <div class="video-link-card">
        <div style="min-width:0;">
          <div style="font-size:12px;color:var(--ink-muted);margin-bottom:2px;">视频外链地址</div>
          <div class="mono" style="word-break:break-all;">${escapeHtml(sys.promoVideoUrl)}</div>
        </div>
        <div style="display:flex;gap:8px;flex-shrink:0;">
          <button class="btn btn-secondary btn-sm" data-copy="${escapeHtml(sys.promoVideoUrl)}" data-copy-label="视频链接" type="button">复制链接</button>
          <a class="btn btn-primary btn-sm" href="${escapeHtml(sys.promoVideoUrl)}" target="_blank" rel="noopener">打开视频</a>
        </div>
      </div>
    `;
  }

  const pptHtml = sys.pptFiles?.length
    ? `<div class="file-list">${sys.pptFiles.map((att) => `
        <div class="file-row">
          <div class="file-row-info">
            <div class="file-row-name">${escapeHtml(att.originalName)}</div>
            <div class="file-row-meta">${formatBytes(att.fileSize)} · 上传于 ${formatDateTime(att.createdAt)}</div>
          </div>
          <div style="display:flex;gap:6px;">
            ${att.originalName.toLowerCase().endsWith('.pdf')
              ? `<a class="btn btn-ghost btn-sm" href="${escapeHtml(att.previewUrl)}" target="_blank" rel="noopener">在线预览</a>`
              : ''}
            <a class="btn btn-secondary btn-sm" href="${escapeHtml(att.downloadUrl)}" download>下载文件</a>
          </div>
        </div>
      `).join('')}</div>`
    : '<p class="muted-note">暂未上传汇报 PPT。</p>';

  els.detailView.innerHTML = `
    <div class="detail-topbar">
      <button id="btnBackToList" class="btn btn-secondary btn-sm" type="button">← 返回台账列表</button>
      ${canWrite() ? `
        <div class="detail-actions">
          <button id="btnDetailEdit" class="btn btn-primary btn-sm" type="button">编辑档案</button>
          <button id="btnDetailDelete" class="btn btn-danger-ghost btn-sm" type="button">删除系统</button>
        </div>
      ` : '<span class="role-chip role-STAFF">只读查阅模式</span>'}
    </div>

    <div class="dossier-header">
      <div class="dossier-title-row">
        <h1>${escapeHtml(sys.name)}</h1>
        <span class="code-tag">${escapeHtml(sys.systemCode)}</span>
        <span class="cat-badge">${escapeHtml(sys.categoryName)}</span>
        <span class="status-pill status-${escapeHtml(sys.status)}">${escapeHtml(statusLabel(sys.status))}</span>
      </div>
      ${sys.summary ? `<p class="dossier-summary">${escapeHtml(sys.summary)}</p>` : ''}
      <div class="dossier-meta-grid">
        <div>
          <div class="meta-box-label">开发负责人</div>
          <div class="meta-box-val">${escapeHtml(sys.devOwner)}</div>
          ${sys.devOwnerContact ? `<div class="meta-box-sub">${escapeHtml(sys.devOwnerContact)}</div>` : ''}
        </div>
        <div>
          <div class="meta-box-label">运维负责人</div>
          <div class="meta-box-val">${escapeHtml(sys.opsOwner)}</div>
          ${sys.opsOwnerContact ? `<div class="meta-box-sub">${escapeHtml(sys.opsOwnerContact)}</div>` : ''}
        </div>
        <div>
          <div class="meta-box-label">系统访问地址</div>
          <div class="meta-box-val">${isSafeHttpUrl(sys.accessUrl)
            ? `<a href="${escapeHtml(sys.accessUrl)}" target="_blank" rel="noopener">${escapeHtml(sys.accessUrl)}</a>`
            : '<span style="color:var(--ink-muted);font-weight:400;">未填写</span>'}</div>
        </div>
        <div>
          <div class="meta-box-label">代码仓库与更新时间</div>
          <div class="meta-box-val">${isSafeHttpUrl(sys.repoUrl)
            ? `<a href="${escapeHtml(sys.repoUrl)}" target="_blank" rel="noopener">${escapeHtml(sys.repoUrl)}</a>`
            : '<span style="color:var(--ink-muted);font-weight:400;">未填写</span>'}</div>
          <div class="meta-box-sub">最近更新：${formatDateTime(sys.updatedAt)}</div>
        </div>
      </div>
    </div>

    <div class="dossier-section">
      <h2>功能描述</h2>
      <p class="description-body">${escapeHtml(sys.description)}</p>
    </div>

    <div class="dossier-section">
      <h2><span>服务器与部署信息</span><span class="section-count">${sys.deployments?.length || 0} 个节点</span></h2>
      ${deploymentsHtml}
    </div>

    <div class="dossier-section">
      <h2><span>系统架构图</span><span class="section-count">${sys.architectureFiles?.length || 0} 份</span></h2>
      ${archHtml}
    </div>

    <div class="dossier-section">
      <h2>宣传视频</h2>
      ${videoHtml}
    </div>

    <div class="dossier-section">
      <h2><span>汇报 PPT</span><span class="section-count">${sys.pptFiles?.length || 0} 份</span></h2>
      ${pptHtml}
    </div>
  `;

  document.getElementById('btnBackToList').addEventListener('click', showListView);
  document.getElementById('btnDetailEdit')?.addEventListener('click', () => openSystemDrawer(sys.id));
  document.getElementById('btnDetailDelete')?.addEventListener('click', () => promptDeleteSystem(sys.id, sys.name));

  els.detailView.querySelectorAll('[data-copy]').forEach((btn) => {
    btn.addEventListener('click', () => copyToClipboard(btn.dataset.copy, btn.dataset.copyLabel || '内容'));
  });

  els.detailView.querySelectorAll('[data-lightbox-src]').forEach((thumb) => {
    thumb.addEventListener('click', () => {
      openLightbox(thumb.dataset.lightboxSrc, thumb.dataset.lightboxName, thumb.dataset.lightboxDl);
    });
  });
}

/* ==================== System Create / Edit Drawer ==================== */

async function openSystemDrawer(systemId) {
  if (!state.categories.length) {
    showToast('请先至少创建一个系统分类', 'error');
    openCategoryModal();
    return;
  }

  state.editingSystemId = systemId;
  state.editingSystemVersion = null;
  state.sessionUploadedIds.clear();
  state.drawerMedia = { promoVideoFile: null, pptFiles: [], architectureFiles: [] };
  hideFormError();
  els.systemForm.reset();
  populateCategorySelect();
  els.deploymentRows.innerHTML = '';

  if (systemId === null) {
    els.drawerTitle.textContent = '录入运维系统';
    if (state.selectedCategoryId) {
      els.fCategoryId.value = String(state.selectedCategoryId);
    }
    addDeploymentRow({ envName: '生产环境' });
    setPromoVideoRadio('NONE');
    renderDrawerMediaLists();
  } else {
    els.drawerTitle.textContent = '编辑系统档案';
    try {
      const detail = await api.getSystem(systemId);
      state.editingSystemVersion = detail.version ?? null;
      document.getElementById('fName').value = detail.name || '';
      els.fCategoryId.value = String(detail.categoryId);
      document.getElementById('fSystemCode').value = detail.systemCode || '';
      document.getElementById('fStatus').value = detail.status || 'RUNNING';
      document.getElementById('fDevOwner').value = detail.devOwner || '';
      document.getElementById('fDevOwnerContact').value = detail.devOwnerContact || '';
      document.getElementById('fOpsOwner').value = detail.opsOwner || '';
      document.getElementById('fOpsOwnerContact').value = detail.opsOwnerContact || '';
      document.getElementById('fAccessUrl').value = detail.accessUrl || '';
      document.getElementById('fRepoUrl').value = detail.repoUrl || '';
      document.getElementById('fSummary').value = detail.summary || '';
      document.getElementById('fDescription').value = detail.description || '';
      document.getElementById('fPromoVideoUrl').value = detail.promoVideoUrl || '';

      setPromoVideoRadio(detail.promoVideoType || 'NONE');
      state.drawerMedia.promoVideoFile = detail.promoVideoFile || null;
      state.drawerMedia.pptFiles = [...(detail.pptFiles || [])];
      state.drawerMedia.architectureFiles = [...(detail.architectureFiles || [])];
      renderDrawerMediaLists();

      if (detail.deployments?.length) {
        detail.deployments.forEach((d) => addDeploymentRow(d));
      } else {
        addDeploymentRow({ envName: '生产环境' });
      }
    } catch (err) {
      showToast(err.message, 'error');
      return;
    }
  }

  updateVideoPanels();
  els.drawerOverlay.classList.remove('hidden');
  document.getElementById('fName').focus();
}

async function closeSystemDrawer(cleanupTempUploads = false) {
  els.drawerOverlay.classList.add('hidden');
  if (cleanupTempUploads) {
    for (const xhr of state.activeUploadXhrs) {
      xhr.abort();
    }
    state.activeUploadXhrs.clear();
    if (state.sessionUploadedIds.size > 0) {
      const ids = [...state.sessionUploadedIds];
      state.sessionUploadedIds.clear();
      await Promise.allSettled(ids.map((id) => api.deleteFile(id)));
    }
  }
}

function populateCategorySelect() {
  els.fCategoryId.innerHTML = state.categories
    .map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`)
    .join('');
}

function setPromoVideoRadio(val) {
  els.systemForm.querySelectorAll('input[name="promoVideoType"]').forEach((r) => {
    r.checked = r.value === val;
  });
}

function getPromoVideoRadio() {
  const checked = els.systemForm.querySelector('input[name="promoVideoType"]:checked');
  return checked ? checked.value : 'NONE';
}

function updateVideoPanels() {
  const mode = getPromoVideoRadio();
  els.videoLinkPanel.classList.toggle('hidden', mode !== 'LINK');
  els.videoUploadPanel.classList.toggle('hidden', mode !== 'UPLOAD');
}

function addDeploymentRow(data = {}) {
  const index = els.deploymentRows.children.length + 1;
  const card = document.createElement('div');
  card.className = 'deploy-editor-item';
  card.innerHTML = `
    <div class="deploy-editor-head">
      <span>服务器部署节点 #${index}</span>
      <button class="btn btn-danger-ghost btn-sm btn-remove-deploy" type="button">移除</button>
    </div>
    <div class="form-grid-2">
      <div class="field">
        <label>部署环境 <span class="req">*</span></label>
        <input data-field="envName" type="text" maxlength="32" value="${escapeHtml(data.envName || '')}" placeholder="生产环境 / 测试环境 / 开发环境" />
      </div>
      <div class="field">
        <label>服务器 IP <span class="req">*</span></label>
        <input data-field="serverIp" type="text" maxlength="64" class="mono" value="${escapeHtml(data.serverIp || '')}" placeholder="例如：10.20.11.15" />
      </div>
      <div class="field">
        <label>服务端口</label>
        <input data-field="serverPort" type="text" maxlength="32" class="mono" value="${escapeHtml(data.serverPort || '')}" placeholder="例如：8080, 9000" />
      </div>
      <div class="field">
        <label>服务器配置 <span class="req">*</span></label>
        <input data-field="serverSpec" type="text" maxlength="255" value="${escapeHtml(data.serverSpec || '')}" placeholder="例如：16C 64G / 2xA100 / Ubuntu 22.04" />
      </div>
      <div class="field">
        <label>部署路径 <span class="req">*</span></label>
        <input data-field="deployPath" type="text" maxlength="255" class="mono" value="${escapeHtml(data.deployPath || '')}" placeholder="例如：/opt/aidept/rag-hub" />
      </div>
      <div class="field">
        <label>启动方式 <span class="req">*</span></label>
        <input data-field="startCommand" type="text" maxlength="512" class="mono" value="${escapeHtml(data.startCommand || '')}" placeholder="例如：docker compose up -d" />
      </div>
    </div>
    <div class="field" style="margin-bottom:0;">
      <label>补充部署说明</label>
      <input data-field="deployNotes" type="text" value="${escapeHtml(data.deployNotes || '')}" placeholder="日志目录、依赖组件或运维注意事项（选填）" />
    </div>
  `;

  card.querySelector('.btn-remove-deploy').addEventListener('click', () => {
    card.remove();
    renumberDeploymentRows();
  });
  els.deploymentRows.appendChild(card);
}

function renumberDeploymentRows() {
  [...els.deploymentRows.children].forEach((card, i) => {
    const title = card.querySelector('.deploy-editor-head span');
    if (title) title.textContent = `服务器部署节点 #${i + 1}`;
  });
}

function collectDeployments() {
  const rows = [];
  const cards = [...els.deploymentRows.children];
  for (let i = 0; i < cards.length; i++) {
    const get = (name) => cards[i].querySelector(`[data-field="${name}"]`).value.trim();
    const row = {
      envName: get('envName'),
      serverIp: get('serverIp'),
      serverPort: get('serverPort'),
      serverSpec: get('serverSpec'),
      deployPath: get('deployPath'),
      startCommand: get('startCommand'),
      deployNotes: get('deployNotes'),
      sortOrder: (i + 1) * 10
    };
    const hasAnyValue = Object.entries(row)
      .filter(([k]) => k !== 'sortOrder' && k !== 'envName')
      .some(([, v]) => Boolean(v));
    if (!hasAnyValue && cards.length === 1) {
      // Allow saving system with 0 servers if user left the initial default blank row untouched
      continue;
    }
    if (!row.envName || !row.serverIp || !row.serverSpec || !row.deployPath || !row.startCommand) {
      throw new Error(`服务器部署节点 #${i + 1} 的必填项（环境、IP、配置、部署路径、启动方式）尚未填写完整`);
    }
    rows.push(row);
  }
  return rows;
}

async function handleVideoFileSelect(e) {
  const file = e.target.files?.[0];
  e.target.value = '';
  if (!file) return;

  showProgress(els.videoUploadProgress, 0);
  let activeXhr = null;
  try {
    const uploaded = await api.uploadFile(
      file,
      'PROMO_VIDEO',
      (pct) => showProgress(els.videoUploadProgress, pct),
      (xhr) => {
        activeXhr = xhr;
        state.activeUploadXhrs.add(xhr);
      }
    );
    const prev = state.drawerMedia.promoVideoFile;
    if (prev && state.sessionUploadedIds.has(prev.id)) {
      state.sessionUploadedIds.delete(prev.id);
      api.deleteFile(prev.id).catch(() => {});
    }
    state.sessionUploadedIds.add(uploaded.id);
    state.drawerMedia.promoVideoFile = uploaded;
    renderDrawerMediaLists();
    showToast('宣传视频上传成功');
  } catch (err) {
    if (err.message !== 'UPLOAD_ABORTED') {
      showFormError(err.message);
    }
  } finally {
    if (activeXhr) state.activeUploadXhrs.delete(activeXhr);
    hideProgress(els.videoUploadProgress);
  }
}

async function handleMultiFileUpload(e, bizType) {
  const files = [...(e.target.files || [])];
  e.target.value = '';
  if (!files.length) return;

  const progressEl = bizType === 'ARCHITECTURE' ? els.archUploadProgress : els.pptUploadProgress;
  const targetArr = bizType === 'ARCHITECTURE' ? state.drawerMedia.architectureFiles : state.drawerMedia.pptFiles;

  for (const file of files) {
    showProgress(progressEl, 0);
    let activeXhr = null;
    try {
      const uploaded = await api.uploadFile(
        file,
        bizType,
        (pct) => showProgress(progressEl, pct),
        (xhr) => {
          activeXhr = xhr;
          state.activeUploadXhrs.add(xhr);
        }
      );
      state.sessionUploadedIds.add(uploaded.id);
      targetArr.push(uploaded);
      renderDrawerMediaLists();
    } catch (err) {
      if (err.message === 'UPLOAD_ABORTED') {
        break;
      }
      showFormError(`文件 ${file.name} 上传失败：${err.message}`);
    } finally {
      if (activeXhr) state.activeUploadXhrs.delete(activeXhr);
    }
  }
  hideProgress(progressEl);
}

function renderDrawerMediaLists() {
  // Promo Video
  const vf = state.drawerMedia.promoVideoFile;
  els.uploadedVideoItem.innerHTML = vf
    ? renderUploadedChip(vf, 'video')
    : '';

  // Architecture
  els.uploadedArchList.innerHTML = state.drawerMedia.architectureFiles
    .map((att) => renderUploadedChip(att, 'arch'))
    .join('');

  // PPT
  els.uploadedPptList.innerHTML = state.drawerMedia.pptFiles
    .map((att) => renderUploadedChip(att, 'ppt'))
    .join('');

  [els.uploadedVideoItem, els.uploadedArchList, els.uploadedPptList].forEach((container) => {
    container.querySelectorAll('[data-remove-att]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const id = Number(btn.dataset.removeAtt);
        const slot = btn.dataset.slot;
        if (slot === 'video') state.drawerMedia.promoVideoFile = null;
        if (slot === 'arch') state.drawerMedia.architectureFiles = state.drawerMedia.architectureFiles.filter((a) => a.id !== id);
        if (slot === 'ppt') state.drawerMedia.pptFiles = state.drawerMedia.pptFiles.filter((a) => a.id !== id);
        if (state.sessionUploadedIds.has(id)) {
          state.sessionUploadedIds.delete(id);
          api.deleteFile(id).catch(() => {});
        }
        renderDrawerMediaLists();
      });
    });
  });
}

function renderUploadedChip(att, slot) {
  return `
    <div class="uploaded-chip">
      <span class="uploaded-chip-name" title="${escapeHtml(att.originalName)}">
        ${escapeHtml(att.originalName)} <span style="color:var(--ink-muted);font-size:12px;">(${formatBytes(att.fileSize)})</span>
      </span>
      <div style="display:flex;gap:6px;flex-shrink:0;">
        <a class="link-btn" href="${escapeHtml(att.previewUrl)}" target="_blank" rel="noopener">预览</a>
        <button class="btn btn-danger-ghost btn-sm" data-remove-att="${att.id}" data-slot="${slot}" type="button">移除</button>
      </div>
    </div>
  `;
}

function showProgress(el, pct) {
  el.classList.remove('hidden');
  el.querySelector('.progress-bar').style.setProperty('--pct', `${pct}%`);
  el.querySelector('span').textContent = `${pct}%`;
}

function hideProgress(el) {
  el.classList.add('hidden');
}

function showFormError(msg) {
  els.formErrorBanner.textContent = msg;
  els.formErrorBanner.classList.remove('hidden');
  els.drawerOverlay.querySelector('.drawer-body').scrollTo({ top: 0, behavior: 'smooth' });
}

function hideFormError() {
  els.formErrorBanner.classList.add('hidden');
  els.formErrorBanner.textContent = '';
}

async function handleSaveSystem(e) {
  e.preventDefault();
  hideFormError();

  let deployments;
  try {
    deployments = collectDeployments();
  } catch (err) {
    showFormError(err.message);
    return;
  }

  const promoVideoType = getPromoVideoRadio();
  const payload = {
    categoryId: Number(els.fCategoryId.value),
    systemCode: document.getElementById('fSystemCode').value.trim() || null,
    name: document.getElementById('fName').value.trim(),
    status: document.getElementById('fStatus').value,
    summary: document.getElementById('fSummary').value.trim() || null,
    description: document.getElementById('fDescription').value.trim(),
    promoVideoType,
    promoVideoUrl: promoVideoType === 'LINK' ? document.getElementById('fPromoVideoUrl').value.trim() : null,
    promoVideoFileId: promoVideoType === 'UPLOAD' ? state.drawerMedia.promoVideoFile?.id || null : null,
    pptFileIds: state.drawerMedia.pptFiles.map((f) => f.id),
    architectureFileIds: state.drawerMedia.architectureFiles.map((f) => f.id),
    devOwner: document.getElementById('fDevOwner').value.trim(),
    devOwnerContact: document.getElementById('fDevOwnerContact').value.trim() || null,
    opsOwner: document.getElementById('fOpsOwner').value.trim(),
    opsOwnerContact: document.getElementById('fOpsOwnerContact').value.trim() || null,
    accessUrl: document.getElementById('fAccessUrl').value.trim() || null,
    repoUrl: document.getElementById('fRepoUrl').value.trim() || null,
    deployments,
    version: state.editingSystemId === null ? null : state.editingSystemVersion
  };

  if (!payload.name) return showFormError('请填写系统名称');
  if (!payload.description) return showFormError('请填写功能描述');
  if (!payload.devOwner) return showFormError('请填写开发负责人');
  if (!payload.opsOwner) return showFormError('请填写运维负责人');
  if (promoVideoType === 'LINK' && !isSafeHttpUrl(payload.promoVideoUrl)) {
    return showFormError('宣传视频链接必须以 http:// 或 https:// 开头');
  }
  if (promoVideoType === 'UPLOAD' && !payload.promoVideoFileId) {
    return showFormError('请先上传本地宣传视频文件');
  }

  els.btnSaveSystem.disabled = true;
  try {
    let saved;
    if (state.editingSystemId === null) {
      saved = await api.createSystem(payload);
      showToast('已新增系统档案');
    } else {
      saved = await api.updateSystem(state.editingSystemId, payload);
      showToast('已更新系统档案');
    }

    // Clean up any temp files uploaded in this session that were NOT submitted (e.g., uploaded video then switched to LINK/NONE)
    const submittedIds = new Set([
      ...(payload.promoVideoFileId ? [payload.promoVideoFileId] : []),
      ...payload.pptFileIds,
      ...payload.architectureFileIds
    ]);
    const unusedTempIds = [...state.sessionUploadedIds].filter((id) => !submittedIds.has(id));
    state.sessionUploadedIds.clear();
    if (unusedTempIds.length > 0) {
      await Promise.allSettled(unusedTempIds.map((id) => api.deleteFile(id)));
    }

    await closeSystemDrawer(false);
    await refreshAll();

    if (state.currentDetail && state.currentDetail.id === saved.id) {
      state.currentDetail = saved;
      renderDetailView(saved);
    }
  } catch (err) {
    showFormError(err.message);
  } finally {
    els.btnSaveSystem.disabled = false;
  }
}

function promptDeleteSystem(id, name) {
  openConfirm(
    '删除被管系统',
    `确定要删除系统“${name}”吗？该操作将同步清除其所有服务器部署信息以及本地上传的架构图、PPT 和视频文件，且不可恢复。`,
    async () => {
      try {
        await api.deleteSystem(id);
        showToast(`已删除“${name}”`);
        if (state.currentDetail && state.currentDetail.id === id) {
          showListView();
        }
        await refreshAll();
      } catch (err) {
        showToast(err.message, 'error');
      }
    }
  );
}

/* ==================== Category Manager Modal ==================== */

function openCategoryModal() {
  hideCatError();
  resetCategoryForm();
  renderCategoryManageList();
  els.categoryModalOverlay.classList.remove('hidden');
  els.catNameInput.focus();
}

function closeCategoryModal() {
  els.categoryModalOverlay.classList.add('hidden');
}

function showCatError(msg) {
  els.catErrorBanner.textContent = msg;
  els.catErrorBanner.classList.remove('hidden');
}

function hideCatError() {
  els.catErrorBanner.classList.add('hidden');
  els.catErrorBanner.textContent = '';
}

function resetCategoryForm() {
  els.catEditId.value = '';
  els.catNameInput.value = '';
  els.catCodeInput.value = '';
  els.catSortInput.value = '10';
  els.catDescInput.value = '';
  els.btnSaveCategory.textContent = '添加分类';
  els.btnResetCatForm.classList.add('hidden');
}

function renderCategoryManageList() {
  if (!state.categories.length) {
    els.categoryManageList.innerHTML = '<p class="muted-note">暂无分类，请在上方新建。</p>';
    return;
  }
  els.categoryManageList.innerHTML = state.categories.map((cat) => `
    <div class="cat-manage-row">
      <div style="min-width:0;">
        <div style="font-weight:600;">
          ${escapeHtml(cat.name)}
          <span class="code-tag" style="margin-left:6px;">${escapeHtml(cat.code)}</span>
          <span style="font-size:12px;color:var(--ink-muted);margin-left:6px;">排序 ${cat.sortOrder} · ${cat.systemCount} 套系统</span>
        </div>
        ${cat.description ? `<div style="font-size:12.5px;color:var(--ink-secondary);">${escapeHtml(cat.description)}</div>` : ''}
      </div>
      <div style="display:flex;gap:4px;flex-shrink:0;">
        <button class="btn btn-ghost btn-sm" data-cat-edit="${cat.id}" type="button">编辑</button>
        <button class="btn btn-danger-ghost btn-sm" data-cat-del="${cat.id}" data-cat-name="${escapeHtml(cat.name)}" type="button">删除</button>
      </div>
    </div>
  `).join('');

  els.categoryManageList.querySelectorAll('[data-cat-edit]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const cat = state.categories.find((c) => c.id === Number(btn.dataset.catEdit));
      if (!cat) return;
      hideCatError();
      els.catEditId.value = String(cat.id);
      els.catNameInput.value = cat.name;
      els.catCodeInput.value = cat.code;
      els.catSortInput.value = String(cat.sortOrder ?? 0);
      els.catDescInput.value = cat.description || '';
      els.btnSaveCategory.textContent = '保存修改';
      els.btnResetCatForm.classList.remove('hidden');
      els.catNameInput.focus();
    });
  });

  els.categoryManageList.querySelectorAll('[data-cat-del]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const id = Number(btn.dataset.catDel);
      const name = btn.dataset.catName;
      hideCatError();
      try {
        await api.deleteCategory(id);
        if (els.catEditId.value === String(id)) {
          resetCategoryForm();
        }
        showToast(`已删除分类“${name}”`);
        await refreshAll();
      } catch (err) {
        showCatError(err.message);
      }
    });
  });
}

async function handleSaveCategory(e) {
  e.preventDefault();
  hideCatError();
  const editId = els.catEditId.value ? Number(els.catEditId.value) : null;
  const payload = {
    name: els.catNameInput.value.trim(),
    code: els.catCodeInput.value.trim() || null,
    description: els.catDescInput.value.trim() || null,
    sortOrder: Number(els.catSortInput.value || 0)
  };
  if (!payload.name) {
    return showCatError('请填写分类名称');
  }
  try {
    if (editId) {
      await api.updateCategory(editId, payload);
      showToast('分类已更新');
    } else {
      await api.createCategory(payload);
      showToast('分类已创建');
    }
    resetCategoryForm();
    await refreshAll();
    if (state.currentDetail) {
      await openSystemDetail(state.currentDetail.id);
    }
  } catch (err) {
    showCatError(err.message);
  }
}

/* ==================== Boss User & Role Management Modal ==================== */

async function openUserModal() {
  if (!canManageUsers()) return;
  hideUserError();
  resetUserForm();
  els.userModalOverlay.classList.remove('hidden');
  await loadUsers();
  els.userUsernameInput.focus();
}

function closeUserModal() {
  els.userModalOverlay.classList.add('hidden');
}

function showUserError(msg) {
  els.userErrorBanner.textContent = msg;
  els.userErrorBanner.classList.remove('hidden');
}

function hideUserError() {
  els.userErrorBanner.textContent = '';
  els.userErrorBanner.classList.add('hidden');
}

function resetUserForm() {
  els.userEditId.value = '';
  els.userUsernameInput.value = '';
  els.userUsernameInput.disabled = false;
  els.userDisplayNameInput.value = '';
  els.userRoleSelect.value = 'STAFF';
  els.userPasswordInput.value = '';
  els.userPasswordInput.placeholder = '初始密码 *（至少 6 位）';
  els.userEnabledCheckbox.checked = true;
  els.btnSaveUser.textContent = '添加账号';
  els.btnResetUserForm.classList.add('hidden');
}

async function loadUsers() {
  try {
    state.users = await api.listUsers();
    renderUserManageList();
  } catch (err) {
    showUserError(err.message);
  }
}

function renderUserManageList() {
  if (!state.users.length) {
    els.userManageList.innerHTML = '<p class="muted-note">暂无用户记录。</p>';
    return;
  }
  els.userManageList.innerHTML = state.users.map((u) => {
    const isMe = state.currentUser && u.id === state.currentUser.id;
    return `
      <div class="cat-manage-row">
        <div style="min-width:0;">
          <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;font-weight:600;">
            <span>${escapeHtml(u.displayName)}</span>
            <span class="code-tag">${escapeHtml(u.username)}</span>
            <span class="role-chip role-${escapeHtml(u.role)}">${escapeHtml(roleShortLabel(u.role))}</span>
            ${isMe ? '<span class="code-tag" style="color:var(--accent);border-color:#C7D9FF;">当前账号</span>' : ''}
            ${!u.enabled ? '<span class="user-disabled-badge">已停用</span>' : ''}
          </div>
          <div style="font-size:12px;color:var(--ink-muted);margin-top:2px;">创建于 ${formatDateTime(u.createdAt)}</div>
        </div>
        <div style="display:flex;gap:4px;flex-shrink:0;">
          <button class="btn btn-ghost btn-sm" data-user-edit="${u.id}" type="button">编辑</button>
          ${!isMe ? `<button class="btn btn-danger-ghost btn-sm" data-user-del="${u.id}" data-user-name="${escapeHtml(u.displayName)}" type="button">删除</button>` : ''}
        </div>
      </div>
    `;
  }).join('');

  els.userManageList.querySelectorAll('[data-user-edit]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = state.users.find((u) => u.id === Number(btn.dataset.userEdit));
      if (!target) return;
      hideUserError();
      els.userEditId.value = String(target.id);
      els.userUsernameInput.value = target.username;
      els.userUsernameInput.disabled = true;
      els.userDisplayNameInput.value = target.displayName;
      els.userRoleSelect.value = target.role;
      els.userPasswordInput.value = '';
      els.userPasswordInput.placeholder = '重置新密码（留空表示不修改）';
      els.userEnabledCheckbox.checked = Boolean(target.enabled);
      els.btnSaveUser.textContent = '保存修改';
      els.btnResetUserForm.classList.remove('hidden');
      els.userDisplayNameInput.focus();
    });
  });

  els.userManageList.querySelectorAll('[data-user-del]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const id = Number(btn.dataset.userDel);
      const name = btn.dataset.userName;
      openConfirm(
        '删除用户账号',
        `确定要删除账号“${name}”吗？删除后该用户将立即无法登录平台。`,
        async () => {
          hideUserError();
          try {
            await api.deleteUser(id);
            if (els.userEditId.value === String(id)) {
              resetUserForm();
            }
            showToast(`已删除账号“${name}”`);
            await loadUsers();
          } catch (err) {
            showUserError(err.message);
          }
        }
      );
    });
  });
}

async function handleSaveUser(e) {
  e.preventDefault();
  hideUserError();

  const editId = els.userEditId.value ? Number(els.userEditId.value) : null;
  const username = els.userUsernameInput.value.trim();
  const displayName = els.userDisplayNameInput.value.trim();
  const role = els.userRoleSelect.value;
  const password = els.userPasswordInput.value;
  const enabled = els.userEnabledCheckbox.checked;

  if (!editId && !username) return showUserError('请填写登录账号');
  if (!displayName) return showUserError('请填写显示姓名');
  if (!editId && (!password || password.length < 6)) return showUserError('新增账号必须设置至少 6 位初始密码');
  if (editId && password && password.length < 6) return showUserError('重置密码长度不能少于 6 位');

  els.btnSaveUser.disabled = true;
  try {
    if (editId) {
      await api.updateUser(editId, {
        displayName,
        role,
        enabled,
        password: password || null
      });
      showToast('账号信息已更新');
      if (state.currentUser && editId === state.currentUser.id) {
        state.currentUser = await api.me();
        applyRolePermissions();
      }
    } else {
      await api.createUser({ username, password, displayName, role, enabled });
      showToast('已新增账号');
    }
    resetUserForm();
    await loadUsers();
  } catch (err) {
    showUserError(err.message);
  } finally {
    els.btnSaveUser.disabled = false;
  }
}

/* ==================== Self Change Password Modal ==================== */

function openPwdModal(forced = false) {
  state.forcePasswordChange = Boolean(forced);
  els.pwdForm.reset();
  els.pwdErrorBanner.textContent = '';
  els.pwdErrorBanner.classList.add('hidden');
  els.pwdForceNotice.classList.toggle('hidden', !state.forcePasswordChange);
  els.btnClosePwdModal.classList.toggle('hidden', state.forcePasswordChange);
  els.btnCancelPwdModal.classList.toggle('hidden', state.forcePasswordChange);
  els.btnForceLogout.classList.toggle('hidden', !state.forcePasswordChange);
  els.pwdModalOverlay.classList.remove('hidden');
  els.oldPwdInput.focus();
}

function closePwdModal() {
  if (state.forcePasswordChange) {
    return;
  }
  els.pwdModalOverlay.classList.add('hidden');
}

async function handleChangePassword(e) {
  e.preventDefault();
  els.pwdErrorBanner.classList.add('hidden');

  const oldPwd = els.oldPwdInput.value;
  const newPwd = els.newPwdInput.value;
  const confirmPwd = els.confirmPwdInput.value;

  if (!oldPwd || !newPwd) {
    els.pwdErrorBanner.textContent = '请填写原密码和新密码';
    els.pwdErrorBanner.classList.remove('hidden');
    return;
  }
  if (newPwd.length < 6) {
    els.pwdErrorBanner.textContent = '新密码长度不能少于 6 位';
    els.pwdErrorBanner.classList.remove('hidden');
    return;
  }
  if (newPwd === oldPwd) {
    els.pwdErrorBanner.textContent = '新密码不能与原密码相同';
    els.pwdErrorBanner.classList.remove('hidden');
    return;
  }
  if (newPwd !== confirmPwd) {
    els.pwdErrorBanner.textContent = '两次输入的新密码不一致';
    els.pwdErrorBanner.classList.remove('hidden');
    return;
  }

  try {
    const wasForced = state.forcePasswordChange;
    await api.changePassword(oldPwd, newPwd);
    state.forcePasswordChange = false;
    state.currentUser = await api.me();
    applyRolePermissions();
    closePwdModal();
    showToast(wasForced ? '密码修改成功，欢迎进入平台' : '密码修改成功');
    if (wasForced) {
      await refreshAll();
    }
  } catch (err) {
    els.pwdErrorBanner.textContent = err.message;
    els.pwdErrorBanner.classList.remove('hidden');
  }
}

/* ==================== Confirm & Lightbox ==================== */

function openConfirm(title, message, onConfirm) {
  els.confirmTitle.textContent = title;
  els.confirmMessage.textContent = message;
  state.confirmAction = onConfirm;
  els.confirmOverlay.classList.remove('hidden');
}

function closeConfirm() {
  state.confirmAction = null;
  els.confirmOverlay.classList.add('hidden');
}

function openLightbox(src, title, downloadUrl) {
  state.lightboxZoom = 1;
  els.lightboxTitle.textContent = title || '系统架构图';
  els.lightboxImg.src = src;
  els.lightboxImg.style.transform = 'scale(1)';
  els.btnZoomReset.textContent = '100%';
  els.lightboxDownload.href = downloadUrl || src;
  els.lightboxOverlay.classList.remove('hidden');
}

function setLightboxZoom(next) {
  state.lightboxZoom = Math.max(0.5, Math.min(3, Number(next.toFixed(2))));
  els.lightboxImg.style.transform = `scale(${state.lightboxZoom})`;
  els.btnZoomReset.textContent = `${Math.round(state.lightboxZoom * 100)}%`;
}

function closeLightbox() {
  els.lightboxOverlay.classList.add('hidden');
  els.lightboxImg.src = '';
}

init();
