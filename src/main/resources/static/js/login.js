import { api } from './api.js?v=20261201';

const form = document.getElementById('loginForm');
const usernameInput = document.getElementById('loginUsername');
const passwordInput = document.getElementById('loginPassword');
const errorBox = document.getElementById('loginError');
const submitBtn = document.getElementById('btnLoginSubmit');

async function checkAlreadyLoggedIn() {
  try {
    await api.me();
    window.location.replace('/');
  } catch {
    // Not logged in; stay on login page
  }
}

function showError(msg) {
  errorBox.textContent = msg;
  errorBox.classList.remove('hidden');
}

function hideError() {
  errorBox.textContent = '';
  errorBox.classList.add('hidden');
}

document.querySelectorAll('[data-fill-user]').forEach((btn) => {
  btn.addEventListener('click', () => {
    hideError();
    usernameInput.value = btn.dataset.fillUser || '';
    passwordInput.value = btn.dataset.fillPass || '';
    submitBtn.focus();
  });
});

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  hideError();
  const username = usernameInput.value.trim();
  const password = passwordInput.value;
  if (!username || !password) {
    showError('请输入登录账号和密码');
    return;
  }

  submitBtn.disabled = true;
  submitBtn.textContent = '正在验证...';
  try {
    await api.login(username, password);
    window.location.replace('/');
  } catch (err) {
    showError(err.message || '登录失败，请检查账号密码');
    submitBtn.disabled = false;
    submitBtn.textContent = '登录进入平台';
  }
});

checkAlreadyLoggedIn();
