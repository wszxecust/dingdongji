/* ==========================================================================
   通用用户权限系统 (RBAC) - API 通信层与公共 UI 工具
   遵循“修改后的 JSP 2 模型”：纯原生 ES6 Fetch / JSON，零外网依赖
   ========================================================================== */
(function (global) {
  'use strict';

  /**
   * 兼容根路径部署 ("/index.html") 与上下文路径部署 ("/rbac/index.html")
   */
  function resolveBasePath() {
    var pathname = global.location.pathname || '/';
    var lastSlash = pathname.lastIndexOf('/');
    var dir = lastSlash >= 0 ? pathname.slice(0, lastSlash) : '';
    return dir === '/' ? '' : dir;
  }

  var BASE_PATH = resolveBasePath();
  var currentSession = { user: null, roles: [], permissions: [] };

  function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function escapeAttr(value) {
    return escapeHtml(value);
  }

  function setCurrentSession(session) {
    if (session && typeof session === 'object') {
      currentSession = {
        user: session.user || null,
        roles: Array.isArray(session.roles) ? session.roles : [],
        permissions: Array.isArray(session.permissions) ? session.permissions : []
      };
    } else {
      currentSession = { user: null, roles: [], permissions: [] };
    }
  }

  function getCurrentSession() {
    return currentSession;
  }

  function formatRoleName(role) {
    if (!role) return '';
    if (typeof role === 'string') return role;
    return role.name || role.roleName || role.code || '';
  }

  function formatRoleCode(role) {
    if (!role) return '';
    if (typeof role === 'string') return role;
    return role.code || role.roleCode || role.name || '';
  }

  function buildUrl(path, query) {
    var url = BASE_PATH + path;
    if (query && typeof query === 'object') {
      var params = [];
      Object.keys(query).forEach(function (key) {
        var val = query[key];
        if (val !== undefined && val !== null) {
          params.push(encodeURIComponent(key) + '=' + encodeURIComponent(String(val)));
        }
      });
      if (params.length > 0) {
        url += (url.indexOf('?') >= 0 ? '&' : '?') + params.join('&');
      }
    }
    return url;
  }

  /**
   * 精致 Toast 提示（替代 window.alert）
   */
  function ensureToastContainer() {
    var el = document.getElementById('toastRoot');
    if (!el) {
      el = document.createElement('div');
      el.id = 'toastRoot';
      el.className = 'toast-container';
      document.body.appendChild(el);
    }
    return el;
  }

  function toast(message, type, duration) {
    var container = ensureToastContainer();
    var kind = type || 'info';
    var wait = typeof duration === 'number' ? duration : (kind === 'error' ? 3800 : 2600);

    var iconSvg = '';
    if (kind === 'success') {
      iconSvg = '<svg class="icon" style="color:#4ade80;margin-top:1px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>';
    } else if (kind === 'error') {
      iconSvg = '<svg class="icon" style="color:#f87171;margin-top:1px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>';
    } else if (kind === 'warning') {
      iconSvg = '<svg class="icon" style="color:#fbbf24;margin-top:1px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>';
    } else {
      iconSvg = '<svg class="icon" style="color:#60a5fa;margin-top:1px" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>';
    }

    var item = document.createElement('div');
    item.className = 'toast ' + kind;
    item.innerHTML = iconSvg + '<span>' + escapeHtml(message) + '</span>';
    container.appendChild(item);

    setTimeout(function () {
      item.classList.add('hide');
      setTimeout(function () {
        if (item.parentNode) item.parentNode.removeChild(item);
      }, 220);
    }, wait);
  }

  /**
   * 居中红色警示模态框：无此权限
   */
  function showPermissionDeniedModal(info) {
    var detail = info || {};
    var session = getCurrentSession();
    var userName = (detail.user && detail.user.username)
      || (session.user && session.user.username)
      || '未知用户';
    var roleArr = Array.isArray(detail.roles) && detail.roles.length
      ? detail.roles
      : session.roles;
    var roleText = (Array.isArray(roleArr) && roleArr.length)
      ? roleArr.map(formatRoleName).filter(Boolean).join('、')
      : '未分配角色';
    var menuCode = detail.menuCode || '未知菜单';
    var opCode = detail.opCode || '';
    var opLabel = detail.opLabel || opCode || '未知操作';
    var opDisplay = opCode && opLabel !== opCode
      ? opLabel + ' (' + opCode + ')'
      : (opLabel || opCode);
    var msg = detail.message || '无此权限';

    var existing = document.getElementById('permDeniedBackdrop');
    if (existing && existing.parentNode) existing.parentNode.removeChild(existing);

    var backdrop = document.createElement('div');
    backdrop.id = 'permDeniedBackdrop';
    backdrop.className = 'modal-backdrop';
    backdrop.style.zIndex = '160';
    backdrop.innerHTML =
      '<div class="modal-dialog modal-danger" role="alertdialog" aria-modal="true">' +
        '<div class="modal-header">' +
          '<h3 class="modal-title">' +
            '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><line x1="9" y1="9" x2="15" y2="15"/><line x1="15" y1="9" x2="9" y2="15"/></svg>' +
            '权限校验未通过' +
          '</h3>' +
          '<button type="button" class="modal-close" data-close aria-label="关闭">&times;</button>' +
        '</div>' +
        '<div class="modal-body">' +
          '<div class="denied-modal-content">' +
            '<div class="denied-big-icon">' +
              '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>' +
            '</div>' +
            '<div class="denied-headline">无此权限</div>' +
            '<p class="denied-sub">后端权限过滤器已实时拦截当前操作请求（HTTP 403）</p>' +
            '<div class="denied-detail-table">' +
              '<div class="denied-detail-row"><span>当前用户</span><span class="fw-600">' + escapeHtml(userName) + '</span></div>' +
              '<div class="denied-detail-row"><span>所属角色</span><span>' + escapeHtml(roleText) + '</span></div>' +
              '<div class="denied-detail-row"><span>请求菜单编码</span><span class="mono">' + escapeHtml(menuCode) + '</span></div>' +
              '<div class="denied-detail-row"><span>请求操作</span><span>' + escapeHtml(opDisplay) + '</span></div>' +
              '<div class="denied-detail-row"><span>服务端反馈</span><span class="text-danger fw-600">' + escapeHtml(msg) + '</span></div>' +
            '</div>' +
          '</div>' +
        '</div>' +
        '<div class="modal-footer" style="justify-content:center">' +
          '<button type="button" class="btn btn-danger" data-close style="min-width:140px">我知道了</button>' +
        '</div>' +
      '</div>';

    function close() {
      document.removeEventListener('keydown', onKey);
      if (backdrop.parentNode) backdrop.parentNode.removeChild(backdrop);
    }

    function onKey(e) {
      if (e.key === 'Escape') close();
    }

    backdrop.querySelectorAll('[data-close]').forEach(function (btn) {
      btn.addEventListener('click', close);
    });
    backdrop.addEventListener('click', function (e) {
      if (e.target === backdrop) close();
    });
    document.addEventListener('keydown', onKey);
    document.body.appendChild(backdrop);
  }

  /**
   * 自定义确认模态框（替代 window.confirm）
   */
  function showConfirmModal(opts) {
    var options = opts || {};
    return new Promise(function (resolve) {
      var backdrop = document.createElement('div');
      backdrop.className = 'modal-backdrop';
      backdrop.style.zIndex = '150';
      var isDanger = !!options.danger;
      backdrop.innerHTML =
        '<div class="modal-dialog modal-sm" role="dialog" aria-modal="true">' +
          '<div class="modal-header">' +
            '<h3 class="modal-title">' +
              (isDanger
                ? '<svg class="icon text-danger" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>'
                : '<svg class="icon text-primary" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>') +
              escapeHtml(options.title || '操作确认') +
            '</h3>' +
            '<button type="button" class="modal-close" data-cancel aria-label="关闭">&times;</button>' +
          '</div>' +
          '<div class="modal-body">' +
            '<p style="margin:0 0 6px;font-size:14px;color:var(--text-main);font-weight:500">' + escapeHtml(options.message || '确定要继续执行此操作吗？') + '</p>' +
            (options.detail ? '<p style="margin:0;font-size:12.5px;color:var(--text-muted)">' + escapeHtml(options.detail) + '</p>' : '') +
          '</div>' +
          '<div class="modal-footer">' +
            '<button type="button" class="btn btn-secondary" data-cancel>' + escapeHtml(options.cancelText || '取消') + '</button>' +
            '<button type="button" class="btn ' + (isDanger ? 'btn-danger' : 'btn-primary') + '" data-confirm>' + escapeHtml(options.confirmText || '确认') + '</button>' +
          '</div>' +
        '</div>';

      function finish(result) {
        document.removeEventListener('keydown', onKey);
        if (backdrop.parentNode) backdrop.parentNode.removeChild(backdrop);
        resolve(result);
      }

      function onKey(e) {
        if (e.key === 'Escape') finish(false);
      }

      backdrop.querySelectorAll('[data-cancel]').forEach(function (el) {
        el.addEventListener('click', function () { finish(false); });
      });
      backdrop.querySelector('[data-confirm]').addEventListener('click', function () { finish(true); });
      backdrop.addEventListener('click', function (e) {
        if (e.target === backdrop) finish(false);
      });
      document.addEventListener('keydown', onKey);
      document.body.appendChild(backdrop);
    });
  }

  var redirectingToLogin = false;

  function redirectToLogin() {
    if (redirectingToLogin) return;
    redirectingToLogin = true;
    var target = (BASE_PATH ? BASE_PATH + '/' : '') + 'login.html';
    global.location.href = target;
  }

  /**
   * 统一 JSON 请求封装，适配后端 Result<T>：{ success, code, message, value, exception }
   */
  async function request(method, path, body, options) {
    var opts = options || {};
    var headers = { 'Accept': 'application/json' };
    var fetchOpts = {
      method: method,
      credentials: 'same-origin',
      headers: headers
    };

    if (body !== undefined && body !== null && method !== 'GET') {
      headers['Content-Type'] = 'application/json; charset=UTF-8';
      fetchOpts.body = JSON.stringify(body);
    }

    var response;
    try {
      response = await fetch(buildUrl(path, opts.query), fetchOpts);
    } catch (err) {
      return {
        ok: false,
        status: 0,
        code: 0,
        message: '无法连接后端服务，请确认服务已启动',
        value: null,
        result: null,
        exception: err ? String(err.message || err) : 'NetworkError'
      };
    }

    var text = '';
    try {
      text = await response.text();
    } catch (e) {
      text = '';
    }

    var data = null;
    if (text) {
      try {
        data = JSON.parse(text);
      } catch (e) {
        data = null;
      }
    }

    var code = data && typeof data.code === 'number' ? data.code : response.status;
    var msg = (data && data.message)
      || (response.status === 401 ? '登录已过期，请重新登录'
        : response.status === 403 ? '无此权限'
        : response.ok ? '操作成功'
        : '请求失败（HTTP ' + response.status + '）');

    if ((response.status === 401 || code === 401) && !opts.skipAuthRedirect) {
      toast('登录状态已失效，正在返回登录页...', 'warning', 1800);
      setTimeout(redirectToLogin, 350);
      return {
        ok: false,
        status: 401,
        code: 401,
        message: msg,
        value: null,
        result: data
      };
    }

    var isForbidden = response.status === 403 || code === 403;
    var isSuccess = response.ok && !isForbidden && (!data || data.success !== false);

    return {
      ok: isSuccess,
      status: response.status,
      code: isForbidden ? 403 : code,
      message: msg,
      value: data ? data.value : null,
      result: data,
      exception: data ? data.exception : null
    };
  }

  /**
   * 按钮级统一权限校验门卫
   * 严禁在界面隐藏无权按钮；所有受控操作点击后先调用 POST /api/permission/check
   */
  async function guardedAction(menuCode, opCode, opLabel, callback) {
    var res = await permission.check(menuCode, opCode);
    if (res.code === 401) {
      return false;
    }
    if (res.code === 403 || (!res.ok && res.status === 403) || (res.ok && res.value === false)) {
      showPermissionDeniedModal({
        menuCode: menuCode,
        opCode: opCode,
        opLabel: opLabel,
        message: res.message || '无此权限'
      });
      return false;
    }
    if (!res.ok) {
      toast(res.message || '权限校验请求失败', 'error');
      return false;
    }
    if (typeof callback === 'function') {
      await callback();
    }
    return true;
  }

  /* ==================== 各模块 API 契约 ==================== */

  var auth = {
    login: function (username, password) {
      return request('POST', '/api/login', { username: username, password: password }, { skipAuthRedirect: true });
    },
    logout: function () {
      return request('POST', '/api/logout', {}, { skipAuthRedirect: true });
    },
    me: function (opts) {
      return request('GET', '/api/me', null, opts);
    }
  };

  var users = {
    list: function (params, opts) {
      var q = {
        keyword: params && params.keyword ? params.keyword : '',
        pageNum: params && params.pageNum ? params.pageNum : 1,
        pageSize: params && params.pageSize ? params.pageSize : 10
      };
      return request('GET', '/api/users', null, Object.assign({}, opts, { query: q }));
    },
    add: function (payload) {
      return request('POST', '/api/users/add', payload);
    },
    update: function (payload) {
      return request('POST', '/api/users/update', payload);
    },
    delete: function (id) {
      return request('POST', '/api/users/delete', { id: id });
    },
    getRoles: function (userId) {
      return request('GET', '/api/users/roles', null, { query: { userId: userId } });
    },
    assignRoles: function (userId, roleIds) {
      return request('POST', '/api/users/assignRoles', { userId: userId, roleIds: roleIds });
    }
  };

  var roles = {
    list: function (params, opts) {
      var q = {
        keyword: params && params.keyword ? params.keyword : '',
        pageNum: params && params.pageNum ? params.pageNum : 1,
        pageSize: params && params.pageSize ? params.pageSize : 10
      };
      return request('GET', '/api/roles', null, Object.assign({}, opts, { query: q }));
    },
    add: function (payload) {
      return request('POST', '/api/roles/add', payload);
    },
    update: function (payload) {
      return request('POST', '/api/roles/update', payload);
    },
    delete: function (id) {
      return request('POST', '/api/roles/delete', { id: id });
    },
    getPermissions: function (roleId) {
      return request('GET', '/api/roles/permissions', null, { query: { roleId: roleId } });
    },
    assignPermissions: function (roleId, menuOperationIds) {
      return request('POST', '/api/roles/assignPermissions', { roleId: roleId, menuOperationIds: menuOperationIds });
    }
  };

  var menus = {
    list: function (params, opts) {
      var q = { keyword: params && params.keyword ? params.keyword : '' };
      return request('GET', '/api/menus', null, Object.assign({}, opts, { query: q }));
    },
    add: function (payload) {
      return request('POST', '/api/menus/add', payload);
    },
    update: function (payload) {
      return request('POST', '/api/menus/update', payload);
    },
    delete: function (id) {
      return request('POST', '/api/menus/delete', { id: id });
    },
    getOperations: function (menuId) {
      return request('GET', '/api/menus/operations', null, { query: { menuId: menuId } });
    },
    assignOperations: function (menuId, operationIds) {
      return request('POST', '/api/menus/assignOperations', { menuId: menuId, operationIds: operationIds });
    }
  };

  var operations = {
    list: function (params, opts) {
      var q = {
        keyword: params && params.keyword ? params.keyword : '',
        pageNum: params && params.pageNum ? params.pageNum : 1,
        pageSize: params && params.pageSize ? params.pageSize : 20
      };
      return request('GET', '/api/operations', null, Object.assign({}, opts, { query: q }));
    },
    add: function (payload) {
      return request('POST', '/api/operations/add', payload);
    },
    update: function (payload) {
      return request('POST', '/api/operations/update', payload);
    },
    delete: function (id) {
      return request('POST', '/api/operations/delete', { id: id });
    }
  };

  var permission = {
    check: function (menuCode, opCode) {
      return request('POST', '/api/permission/check', { menuCode: menuCode, opCode: opCode });
    },
    matrix: function (opts) {
      return request('GET', '/api/permission/matrix', null, opts);
    },
    my: function (opts) {
      return request('GET', '/api/permission/my', null, opts);
    },
    demoExec: function (menuCode, opCode, targetName) {
      return request('POST', '/api/permission/demo-exec', {
        menuCode: menuCode,
        opCode: opCode,
        targetName: targetName
      });
    }
  };

  var ai = {
    chat: function (question) {
      return request('POST', '/api/ai/chat', { question: question });
    },
    getConfig: function (opts) {
      return request('GET', '/api/ai/config', null, opts);
    },
    saveConfig: function (payload) {
      return request('POST', '/api/ai/config', payload);
    }
  };

  global.API = {
    basePath: BASE_PATH,
    escapeHtml: escapeHtml,
    escapeAttr: escapeAttr,
    formatRoleName: formatRoleName,
    formatRoleCode: formatRoleCode,
    setCurrentSession: setCurrentSession,
    getCurrentSession: getCurrentSession,
    toast: toast,
    showPermissionDeniedModal: showPermissionDeniedModal,
    showConfirmModal: showConfirmModal,
    redirectToLogin: redirectToLogin,
    request: request,
    guardedAction: guardedAction,
    auth: auth,
    users: users,
    roles: roles,
    menus: menus,
    operations: operations,
    permission: permission,
    ai: ai
  };
})(window);
