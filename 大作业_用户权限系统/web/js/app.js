/* ==========================================================================
   通用用户权限系统 (RBAC) - 主控制台交互逻辑
   严格遵循按钮级 guardedAction 鉴权、零 alert/confirm、全动态文本转义
   ========================================================================== */
(function () {
  'use strict';

  var API = window.API;
  var esc = API.escapeHtml;
  var attr = API.escapeAttr;

  var VIEW_META = {
    overview: { title: '系统概览', sub: '通用用户权限系统 (RBAC) · 实时权限态监控与验收导航' },
    users: { title: '用户管理', sub: '菜单编码：user_mgr · 分页检索、账号维护与多角色分配' },
    roles: { title: '角色管理', sub: '菜单编码：role_mgr · 角色维护与菜单-操作权限矩阵授权' },
    menus: { title: '功能菜单管理', sub: '菜单编码：menu_mgr · 树形目录展示与操作按钮绑定' },
    operations: { title: '操作管理', sub: '菜单编码：op_mgr · 维护系统内所有原子操作按钮定义' },
    workbench: { title: '业务文档演示工作台', sub: '实时触发 doc_open / doc_create 鉴权与操作审计日志' },
    assistant: { title: 'DeepSeek 智能助手', sub: '支持作者信息、功能介绍与体系结构问答（在线/本地双模）' }
  };

  var state = {
    view: 'overview',
    users: { keyword: '', pageNum: 1, pageSize: 10, total: 0, list: [] },
    roles: { keyword: '', pageNum: 1, pageSize: 10, total: 0, list: [] },
    menus: { keyword: '', list: [] },
    ops: { keyword: '', pageNum: 1, pageSize: 20, total: 0, list: [] },
    auditLogs: [],
    aiConfig: null,
    chatInited: false,
    chatBusy: false
  };

  function $(id) { return document.getElementById(id); }

  function renderLoadingBox(text) {
    return '<div class="state-box"><span class="spinner spinner-dark"></span><p style="margin-top:10px">' + esc(text || '正在加载数据...') + '</p></div>';
  }

  function renderEmptyBox(title, desc) {
    return '<div class="state-box"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6"><rect x="3" y="4" width="18" height="16" rx="2"/><line x1="3" y1="10" x2="21" y2="10"/></svg><h4>' + esc(title || '暂无数据') + '</h4><p>' + esc(desc || '当前查询条件下没有匹配的记录。') + '</p></div>';
  }

  function renderNoPermBox(menuCode, opCode) {
    var key = menuCode + (opCode ? ':' + opCode : '');
    return '<div class="denied-inline-box">' +
      '<div class="denied-inline-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><line x1="9" y1="9" x2="15" y2="15"/><line x1="15" y1="9" x2="9" y2="15"/></svg></div>' +
      '<h4>无此权限（HTTP 403）</h4>' +
      '<p>当前账号未被授予 <span class="mono">' + esc(key) + '</span> 访问权限，后端已拒绝返回列表数据。</p>' +
      '<span class="denied-inline-tip">提示：可切换管理员账号或前往“角色管理 → 分配权限”动态授权</span>' +
    '</div>';
  }

  function openModal(opts) {
    var root = $('modalRoot');
    if (!root) return null;
    root.innerHTML = '';
    var sizeCls = opts.size === 'lg' ? ' modal-lg' : (opts.size === 'sm' ? ' modal-sm' : '');
    var backdrop = document.createElement('div');
    backdrop.className = 'modal-backdrop';
    backdrop.innerHTML =
      '<div class="modal-dialog' + sizeCls + '" role="dialog" aria-modal="true">' +
        '<div class="modal-header">' +
          '<h3 class="modal-title">' + esc(opts.title || '对话框') + '</h3>' +
          '<button type="button" class="modal-close" data-modal-close aria-label="关闭">&times;</button>' +
        '</div>' +
        '<div class="modal-body">' +
          '<div class="form-error-inline hidden" data-modal-err></div>' +
          (opts.bodyHtml || '') +
        '</div>' +
        (opts.hideFooter ? '' :
          '<div class="modal-footer">' +
            '<button type="button" class="btn btn-secondary" data-modal-close>' + esc(opts.cancelText || '取消') + '</button>' +
            '<button type="button" class="btn btn-primary" data-modal-confirm>' + esc(opts.confirmText || '保存') + '</button>' +
          '</div>') +
      '</div>';

    var errBox = backdrop.querySelector('[data-modal-err]');
    var confirmBtn = backdrop.querySelector('[data-modal-confirm]');
    var busy = false;
    function onKey(e) { if (e.key === 'Escape' && !busy) close(); }
    function close() {
      document.removeEventListener('keydown', onKey);
      if (backdrop.parentNode) backdrop.parentNode.removeChild(backdrop);
    }
    var ctx = {
      el: backdrop,
      close: close,
      setError: function (msg) {
        if (!msg) { errBox.classList.add('hidden'); errBox.textContent = ''; return; }
        errBox.textContent = msg;
        errBox.classList.remove('hidden');
      },
      setBusy: function (flag, label) {
        busy = !!flag;
        if (!confirmBtn) return;
        confirmBtn.disabled = busy;
        if (busy) {
          confirmBtn.dataset.orig = confirmBtn.textContent;
          confirmBtn.innerHTML = '<span class="spinner"></span> ' + esc(label || '提交中...');
        } else if (confirmBtn.dataset.orig) {
          confirmBtn.textContent = confirmBtn.dataset.orig;
        }
      }
    };

    backdrop.querySelectorAll('[data-modal-close]').forEach(function (btn) {
      btn.addEventListener('click', function () { if (!busy) close(); });
    });
    backdrop.addEventListener('click', function (e) { if (e.target === backdrop && !busy) close(); });
    if (confirmBtn && typeof opts.onConfirm === 'function') {
      confirmBtn.addEventListener('click', function () {
        if (!busy) { ctx.setError(''); opts.onConfirm(ctx); }
      });
    }
    document.addEventListener('keydown', onKey);
    root.appendChild(backdrop);
    if (typeof opts.onOpen === 'function') opts.onOpen(ctx);
    return ctx;
  }

  function renderPagination(containerId, pageNum, pageSize, total, onPage) {
    var box = $(containerId);
    if (!box) return;
    if (!total || total <= 0) { box.innerHTML = ''; return; }
    var totalPages = Math.max(1, Math.ceil(total / pageSize));
    var cur = Math.min(Math.max(1, pageNum), totalPages);
    box.innerHTML =
      '<span>共 <strong>' + total + '</strong> 条记录 · 每页 ' + pageSize + ' 条</span>' +
      '<div class="pagination-controls">' +
        '<button type="button" class="btn btn-secondary btn-xs" data-pg="' + (cur - 1) + '"' + (cur <= 1 ? ' disabled' : '') + '>上一页</button>' +
        '<span class="page-info">第 ' + cur + ' / ' + totalPages + ' 页</span>' +
        '<button type="button" class="btn btn-secondary btn-xs" data-pg="' + (cur + 1) + '"' + (cur >= totalPages ? ' disabled' : '') + '>下一页</button>' +
      '</div>';
    box.querySelectorAll('[data-pg]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var target = parseInt(btn.getAttribute('data-pg'), 10);
        if (target >= 1 && target <= totalPages && target !== cur) onPage(target);
      });
    });
  }

  function setMobileSidebar(open) {
    var sb = $('sidebar');
    var ov = $('sidebarOverlay');
    if (sb) sb.classList.toggle('open', !!open);
    if (ov) ov.classList.toggle('open', !!open);
  }

  function switchView(viewName) {
    var meta = VIEW_META[viewName] ? viewName : 'overview';
    state.view = meta;
    document.querySelectorAll('.nav-item[data-view]').forEach(function (btn) {
      btn.classList.toggle('active', btn.getAttribute('data-view') === meta);
    });
    document.querySelectorAll('.view-panel').forEach(function (panel) {
      panel.classList.toggle('active', panel.id === 'view-' + meta);
    });
    if ($('pageTitle')) $('pageTitle').textContent = VIEW_META[meta].title;
    if ($('pageSubtitle')) $('pageSubtitle').textContent = VIEW_META[meta].sub;
    setMobileSidebar(false);
    if (meta === 'overview') loadOverview();
    else if (meta === 'users') loadUsers(state.users.pageNum);
    else if (meta === 'roles') loadRoles(state.roles.pageNum);
    else if (meta === 'menus') loadMenus();
    else if (meta === 'operations') loadOperations(state.ops.pageNum);
    else if (meta === 'assistant') { ensureChatWelcome(); loadAiConfig(); }
  }

  function renderRolePills(roles, lightStyle) {
    if (!Array.isArray(roles) || !roles.length) {
      return '<span class="pill ' + (lightStyle ? 'pill-amber' : 'pill-slate') + '">未分配角色</span>';
    }
    return roles.map(function (r) {
      return '<span class="pill ' + (lightStyle ? 'pill-cyan' : 'pill-blue') + '">' + esc(API.formatRoleName(r)) + '</span>';
    }).join('');
  }

  async function refreshSession() {
    var res = await API.auth.me();
    if (!res.ok || !res.value) return false;
    API.setCurrentSession(res.value);
    var user = res.value.user || {};
    var roles = Array.isArray(res.value.roles) ? res.value.roles : [];
    var perms = Array.isArray(res.value.permissions) ? res.value.permissions : [];
    var name = user.username || '用户';
    if ($('topUserAvatar')) $('topUserAvatar').textContent = name.charAt(0).toUpperCase();
    if ($('topUserName')) $('topUserName').textContent = name;
    if ($('topUserRoles')) $('topUserRoles').innerHTML = renderRolePills(roles, false);
    if ($('workbenchUserHint')) {
      $('workbenchUserHint').innerHTML = '<span class="pill pill-slate">当前账号：' + esc(name) + '</span>' + renderRolePills(roles, false);
    }
    if ($('heroGreeting')) $('heroGreeting').textContent = '欢迎回来，' + name;
    if ($('heroMeta')) {
      $('heroMeta').innerHTML = '<span class="pill pill-slate">账号：' + esc(name) + '</span>' +
        roles.map(function (r) { return '<span class="pill pill-indigo">' + esc(API.formatRoleName(r)) + '</span>'; }).join('') +
        '<span class="pill pill-green">有效权限：' + perms.length + ' 项</span>';
    }
    if ($('kpiPerms')) $('kpiPerms').textContent = String(perms.length);
    if ($('overviewPermList')) {
      $('overviewPermList').innerHTML = perms.length
        ? perms.map(function (p) { return '<span class="pill pill-blue mono">' + esc(p) + '</span>'; }).join('')
        : '<span class="text-muted">当前账号暂未授予任何 menu:op 权限。</span>';
    }
    return true;
  }

  async function loadOverview() {
    var results = await Promise.all([
      API.users.list({ pageNum: 1, pageSize: 1 }),
      API.roles.list({ pageNum: 1, pageSize: 1 }),
      API.menus.list({ keyword: '' })
    ]);
    var uRes = results[0], rRes = results[1], mRes = results[2];
    if ($('kpiUsers')) $('kpiUsers').textContent = (uRes.ok && uRes.value) ? String(uRes.value.total || 0) : '—';
    if ($('kpiUsersNote')) $('kpiUsersNote').textContent = uRes.ok ? '来自 user_mgr 查询统计' : (uRes.code === 403 ? '当前账号无 user_mgr:query 权限' : '统计暂不可用');
    if ($('kpiRoles')) $('kpiRoles').textContent = (rRes.ok && rRes.value) ? String(rRes.value.total || 0) : '—';
    if ($('kpiRolesNote')) $('kpiRolesNote').textContent = rRes.ok ? 'RBAC 权限集合定义' : (rRes.code === 403 ? '当前账号无 role_mgr:query 权限' : '统计暂不可用');
    if ($('kpiMenus')) $('kpiMenus').textContent = (mRes.ok && Array.isArray(mRes.value)) ? String(mRes.value.length) : '—';
    if ($('kpiMenusNote')) $('kpiMenusNote').textContent = mRes.ok ? '多级目录与业务菜单' : (mRes.code === 403 ? '当前账号无 menu_mgr:query 权限' : '统计暂不可用');
  }

  /* ==================== 用户管理 (user_mgr) ==================== */
  async function loadUsers(pageNum) {
    if (pageNum) state.users.pageNum = pageNum;
    var box = $('usersTableContainer');
    if (!box) return;
    box.innerHTML = renderLoadingBox('正在加载用户列表...');
    var res = await API.users.list({ keyword: state.users.keyword, pageNum: state.users.pageNum, pageSize: state.users.pageSize });
    if (res.code === 401) return;
    if (res.code === 403) { box.innerHTML = renderNoPermBox('user_mgr', 'query'); renderPagination('usersPagination', 1, 10, 0); return; }
    if (!res.ok || !res.value) { box.innerHTML = renderEmptyBox('加载失败', res.message || '无法获取用户列表'); return; }
    state.users.list = Array.isArray(res.value.list) ? res.value.list : [];
    state.users.total = res.value.total || 0;
    renderUsersTable(state.users.list);
    renderPagination('usersPagination', state.users.pageNum, state.users.pageSize, state.users.total, function (p) { loadUsers(p); });
  }

  function renderUsersTable(list) {
    var box = $('usersTableContainer');
    if (!list.length) { box.innerHTML = renderEmptyBox('暂无用户记录', '请调整筛选条件或点击“新增用户”。'); return; }
    var rows = list.map(function (u) {
      var roleText = u.roleNames ? String(u.roleNames).split(/[,，、]/).map(function (s) { return s.trim(); }).filter(Boolean) : [];
      var roleHtml = roleText.length ? roleText.map(function (n) { return '<span class="pill pill-indigo">' + esc(n) + '</span>'; }).join('') : '<span class="text-muted">未分配</span>';
      var statusHtml = Number(u.status) === 0 ? '<span class="pill pill-red">禁用</span>' : '<span class="pill pill-green">正常</span>';
      return '<tr>' +
        '<td class="mono">' + esc(u.id) + '</td>' +
        '<td class="fw-600">' + esc(u.username) + '</td>' +
        '<td>' + esc(u.email || '—') + '</td>' +
        '<td class="mono">' + esc(u.phone || '—') + '</td>' +
        '<td><div class="pill-list">' + roleHtml + '</div></td>' +
        '<td>' + statusHtml + '</td>' +
        '<td class="mono text-muted">' + esc(u.createTime || '—') + '</td>' +
        '<td><div class="row-actions">' +
          '<button type="button" class="btn btn-outline-primary btn-xs" data-u-act="roles" data-id="' + attr(u.id) + '">分配角色</button>' +
          '<button type="button" class="btn btn-secondary btn-xs" data-u-act="edit" data-id="' + attr(u.id) + '">修改</button>' +
          '<button type="button" class="btn btn-outline-danger btn-xs" data-u-act="del" data-id="' + attr(u.id) + '">删除</button>' +
        '</div></td></tr>';
    }).join('');
    box.innerHTML = '<div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th><th>用户名</th><th>邮箱</th><th>手机号</th><th>所属角色</th><th>状态</th><th>创建时间</th><th style="width:210px">操作</th></tr></thead><tbody>' + rows + '</tbody></table></div>';
    box.querySelectorAll('[data-u-act]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var id = Number(btn.getAttribute('data-id'));
        var user = state.users.list.find(function (item) { return Number(item.id) === id; });
        if (!user) return;
        var act = btn.getAttribute('data-u-act');
        if (act === 'edit') API.guardedAction('user_mgr', 'edit', '修改', function () { openUserFormModal(user); });
        else if (act === 'roles') API.guardedAction('user_mgr', 'assign_role', '分配角色', function () { openAssignRolesModal(user); });
        else if (act === 'del') API.guardedAction('user_mgr', 'delete', '删除', async function () {
          var ok = await API.showConfirmModal({ title: '删除用户', message: '确定删除用户 “' + user.username + '” 吗？', detail: '系统禁止删除 admin 与当前正在登录的账号。', danger: true, confirmText: '确认删除' });
          if (!ok) return;
          var r = await API.users.delete(user.id);
          if (r.code === 403) API.showPermissionDeniedModal({ menuCode: 'user_mgr', opCode: 'delete', opLabel: '删除', message: r.message });
          else if (!r.ok) API.toast(r.message || '删除失败', 'error');
          else { API.toast('用户已删除', 'success'); loadUsers(); loadOverview(); }
        });
      });
    });
  }

  async function openUserFormModal(user) {
    var isEdit = !!user;
    var rolesHtml = '';
    var hasRolePicker = false;
    if (!isEdit) {
      var rRes = await API.roles.list({ pageNum: 1, pageSize: 100 });
      if (rRes.ok && rRes.value && Array.isArray(rRes.value.list) && rRes.value.list.length) {
        hasRolePicker = true;
        rolesHtml = '<div class="form-group"><label class="form-label">同步勾选初始角色</label><div class="check-card-grid" id="userInitRoles">' +
          rRes.value.list.map(function (r) {
            return '<label class="check-card"><input type="checkbox" value="' + attr(r.id) + '" /><div class="check-card-body"><strong>' + esc(r.name) + '</strong><span class="mono">' + esc(r.code) + '</span></div></label>';
          }).join('') + '</div></div>';
      } else {
        rolesHtml = '<div class="form-hint" style="margin-top:4px">提示：当前账号暂无角色列表查询权限或无可用角色，可在创建后通过“分配角色”授予。</div>';
      }
    }
    openModal({
      title: isEdit ? '修改用户：' + user.username : '新增用户',
      size: 'md',
      bodyHtml:
        '<div class="form-grid-2">' +
          '<div class="form-group"><label class="form-label">用户名 <span class="req">*</span></label><input id="ufUsername" class="form-control" value="' + attr(isEdit ? user.username : '') + '" placeholder="请输入用户名" /></div>' +
          '<div class="form-group"><label class="form-label">' + (isEdit ? '新密码（留空保持原密码）' : '密码（留空默认 123456）') + '</label><input id="ufPassword" type="password" class="form-control" placeholder="' + (isEdit ? '不修改请留空' : '默认 123456') + '" /></div>' +
          '<div class="form-group"><label class="form-label">邮箱</label><input id="ufEmail" class="form-control" value="' + attr(isEdit ? (user.email || '') : '') + '" placeholder="example@ecust.edu.cn" /></div>' +
          '<div class="form-group"><label class="form-label">手机号</label><input id="ufPhone" class="form-control" value="' + attr(isEdit ? (user.phone || '') : '') + '" placeholder="13800000000" /></div>' +
          '<div class="form-group"><label class="form-label">状态</label><select id="ufStatus" class="form-select"><option value="1"' + (!isEdit || Number(user.status) !== 0 ? ' selected' : '') + '>正常启用</option><option value="0"' + (isEdit && Number(user.status) === 0 ? ' selected' : '') + '>禁用</option></select></div>' +
          '<div class="form-group"><label class="form-label">备注</label><input id="ufRemark" class="form-control" value="' + attr(isEdit ? (user.remark || '') : '') + '" placeholder="可选说明" /></div>' +
        '</div>' + rolesHtml,
      onOpen: function (ctx) {
        ctx.el.querySelectorAll('.check-card input[type="checkbox"]').forEach(function (cb) {
          cb.addEventListener('change', function () { cb.closest('.check-card').classList.toggle('checked', cb.checked); });
        });
      },
      onConfirm: async function (ctx) {
        var username = ($('ufUsername').value || '').trim();
        if (!username) { ctx.setError('用户名不能为空'); return; }
        var payload = {
          username: username,
          password: ($('ufPassword').value || '').trim(),
          email: ($('ufEmail').value || '').trim(),
          phone: ($('ufPhone').value || '').trim(),
          status: Number($('ufStatus').value),
          remark: ($('ufRemark').value || '').trim()
        };
        if (isEdit) payload.id = user.id;
        else if (hasRolePicker) {
          payload.roleIds = Array.from(ctx.el.querySelectorAll('#userInitRoles input:checked')).map(function (c) { return Number(c.value); });
        }
        ctx.setBusy(true, '保存中...');
        var res = isEdit ? await API.users.update(payload) : await API.users.add(payload);
        ctx.setBusy(false);
        if (res.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'user_mgr', opCode: isEdit ? 'edit' : 'add', opLabel: isEdit ? '修改' : '新增', message: res.message }); return; }
        if (!res.ok) { ctx.setError(res.message || '保存失败'); return; }
        ctx.close();
        API.toast(res.message || (isEdit ? '修改成功' : '新增成功'), 'success');
        loadUsers(isEdit ? state.users.pageNum : 1);
        loadOverview();
      }
    });
  }

  async function openAssignRolesModal(user) {
    var res = await API.users.getRoles(user.id);
    if (res.code === 403) { API.showPermissionDeniedModal({ menuCode: 'user_mgr', opCode: 'assign_role', opLabel: '分配角色', message: res.message }); return; }
    if (!res.ok || !res.value) { API.toast(res.message || '获取用户角色失败', 'error'); return; }
    var allRoles = Array.isArray(res.value.allRoles) ? res.value.allRoles : [];
    var owned = new Set((res.value.userRoleIds || []).map(Number));
    var body = allRoles.length
      ? '<p class="text-muted" style="margin:0 0 12px">请为 <strong>' + esc(user.username) + '</strong> 勾选所属角色（支持多角色权限并集）：</p><div class="check-card-grid" id="assignRolesGrid">' +
        allRoles.map(function (r) {
          var ck = owned.has(Number(r.id));
          return '<label class="check-card' + (ck ? ' checked' : '') + '"><input type="checkbox" value="' + attr(r.id) + '"' + (ck ? ' checked' : '') + ' /><div class="check-card-body"><strong>' + esc(r.name) + '</strong><span class="mono">' + esc(r.code) + (r.description ? ' · ' + esc(r.description) : '') + '</span></div></label>';
        }).join('') + '</div>'
      : renderEmptyBox('暂无可用角色', '请先在“角色管理”中创建角色。');
    openModal({
      title: '分配角色：' + user.username,
      size: 'md',
      bodyHtml: body,
      onOpen: function (ctx) {
        ctx.el.querySelectorAll('.check-card input[type="checkbox"]').forEach(function (cb) {
          cb.addEventListener('change', function () { cb.closest('.check-card').classList.toggle('checked', cb.checked); });
        });
      },
      onConfirm: async function (ctx) {
        var ids = Array.from(ctx.el.querySelectorAll('#assignRolesGrid input:checked')).map(function (c) { return Number(c.value); });
        ctx.setBusy(true, '保存中...');
        var r = await API.users.assignRoles(user.id, ids);
        ctx.setBusy(false);
        if (r.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'user_mgr', opCode: 'assign_role', opLabel: '分配角色', message: r.message }); return; }
        if (!r.ok) { ctx.setError(r.message || '分配角色失败'); return; }
        ctx.close();
        API.toast('角色分配已生效', 'success');
        loadUsers();
        await refreshSession();
      }
    });
  }

  function bindUserEvents() {
    var runSearch = function () { API.guardedAction('user_mgr', 'query', '查询', function () { state.users.keyword = ($('userKeyword').value || '').trim(); loadUsers(1); }); };
    if ($('userSearchBtn')) $('userSearchBtn').addEventListener('click', runSearch);
    if ($('userKeyword')) $('userKeyword').addEventListener('keydown', function (e) { if (e.key === 'Enter') runSearch(); });
    if ($('userResetBtn')) $('userResetBtn').addEventListener('click', function () { API.guardedAction('user_mgr', 'query', '查询', function () { $('userKeyword').value = ''; state.users.keyword = ''; loadUsers(1); }); });
    if ($('userAddBtn')) $('userAddBtn').addEventListener('click', function () { API.guardedAction('user_mgr', 'add', '新增', function () { openUserFormModal(null); }); });
  }

  /* ==================== 共用菜单-操作权限矩阵 ==================== */
  function buildMatrixHtml(matrix, selectedSet, prefix) {
    var rows = Array.isArray(matrix) ? matrix : [];
    var total = 0;
    var groupsHtml = rows.map(function (m) {
      var binds = Array.isArray(m.bindings) ? m.bindings : [];
      if (!binds.length) return '';
      total += binds.length;
      var pills = binds.map(function (b) {
        var moId = Number(b.menuOperationId);
        var ck = selectedSet.has(moId);
        return '<label class="check-pill' + (ck ? ' checked' : '') + '">' +
          '<input type="checkbox" data-mx-cb="' + attr(prefix) + '" data-group="' + attr(m.menuId) + '" value="' + attr(moId) + '"' + (ck ? ' checked' : '') + ' />' +
          '<span>' + esc(b.operationName || b.operationCode) + '</span>' +
          '<span class="mono text-muted" style="font-size:11px">' + esc(b.operationCode) + '</span>' +
        '</label>';
      }).join('');
      return '<div class="matrix-group">' +
        '<div class="matrix-group-head">' +
          '<div class="matrix-group-title">' + esc(m.menuName || m.menuCode) + ' <span class="pill pill-slate mono">' + esc(m.menuCode) + '</span></div>' +
          '<div style="display:flex;gap:6px">' +
            '<button type="button" class="btn btn-ghost btn-xs" data-mx-g="' + attr(m.menuId) + '" data-mx-act="all">全选</button>' +
            '<button type="button" class="btn btn-ghost btn-xs" data-mx-g="' + attr(m.menuId) + '" data-mx-act="none">清空</button>' +
          '</div>' +
        '</div>' +
        '<div class="matrix-group-body">' + pills + '</div>' +
      '</div>';
    }).join('');
    if (!groupsHtml) return renderEmptyBox('暂无可授权权限项', '请先在“功能菜单管理 → 分配操作”中为菜单绑定操作。');
    return '<div class="matrix-toolbar">' +
      '<span class="text-muted" style="font-size:12.5px">已选 <strong id="' + attr(prefix) + 'Count">0</strong> / ' + total + ' 项菜单-操作权限</span>' +
      '<div style="display:flex;gap:6px">' +
        '<button type="button" class="btn btn-secondary btn-xs" data-mx-all="' + attr(prefix) + '" data-act="all">全选</button>' +
        '<button type="button" class="btn btn-secondary btn-xs" data-mx-all="' + attr(prefix) + '" data-act="inv">反选</button>' +
        '<button type="button" class="btn btn-secondary btn-xs" data-mx-all="' + attr(prefix) + '" data-act="none">清空</button>' +
      '</div>' +
    '</div><div class="matrix-list">' + groupsHtml + '</div>';
  }

  function bindMatrixControls(root, prefix) {
    var cbs = function () { return root.querySelectorAll('input[data-mx-cb="' + prefix + '"]'); };
    var sync = function () {
      var n = 0;
      cbs().forEach(function (cb) {
        cb.closest('.check-pill').classList.toggle('checked', cb.checked);
        if (cb.checked) n++;
      });
      var el = root.querySelector('#' + prefix + 'Count');
      if (el) el.textContent = String(n);
    };
    cbs().forEach(function (cb) { cb.addEventListener('change', sync); });
    root.querySelectorAll('[data-mx-all="' + prefix + '"]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var act = btn.getAttribute('data-act');
        cbs().forEach(function (cb) { cb.checked = act === 'all' ? true : (act === 'none' ? false : !cb.checked); });
        sync();
      });
    });
    root.querySelectorAll('[data-mx-g]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var gid = btn.getAttribute('data-mx-g');
        var val = btn.getAttribute('data-mx-act') === 'all';
        root.querySelectorAll('input[data-mx-cb="' + prefix + '"][data-group="' + gid + '"]').forEach(function (cb) { cb.checked = val; });
        sync();
      });
    });
    sync();
  }

  function getCheckedMatrixIds(root, prefix) {
    return Array.from(root.querySelectorAll('input[data-mx-cb="' + prefix + '"]:checked')).map(function (cb) { return Number(cb.value); });
  }

  /* ==================== 角色管理 (role_mgr) ==================== */
  async function loadRoles(pageNum) {
    if (pageNum) state.roles.pageNum = pageNum;
    var box = $('rolesTableContainer');
    if (!box) return;
    box.innerHTML = renderLoadingBox('正在加载角色列表...');
    var res = await API.roles.list({ keyword: state.roles.keyword, pageNum: state.roles.pageNum, pageSize: state.roles.pageSize });
    if (res.code === 401) return;
    if (res.code === 403) { box.innerHTML = renderNoPermBox('role_mgr', 'query'); renderPagination('rolesPagination', 1, 10, 0); return; }
    if (!res.ok || !res.value) { box.innerHTML = renderEmptyBox('加载失败', res.message || '无法获取角色列表'); return; }
    state.roles.list = Array.isArray(res.value.list) ? res.value.list : [];
    state.roles.total = res.value.total || 0;
    renderRolesTable(state.roles.list);
    renderPagination('rolesPagination', state.roles.pageNum, state.roles.pageSize, state.roles.total, function (p) { loadRoles(p); });
  }

  function renderRolesTable(list) {
    var box = $('rolesTableContainer');
    if (!list.length) { box.innerHTML = renderEmptyBox('暂无角色记录', '点击“新增角色”创建并授权新角色。'); return; }
    var rows = list.map(function (r) {
      return '<tr>' +
        '<td class="mono">' + esc(r.id) + '</td>' +
        '<td class="fw-600">' + esc(r.name) + '</td>' +
        '<td><span class="pill pill-indigo mono">' + esc(r.code) + '</span></td>' +
        '<td>' + esc(r.description || '—') + '</td>' +
        '<td class="mono text-muted">' + esc(r.createTime || '—') + '</td>' +
        '<td><div class="row-actions">' +
          '<button type="button" class="btn btn-outline-primary btn-xs" data-r-act="perms" data-id="' + attr(r.id) + '">分配权限</button>' +
          '<button type="button" class="btn btn-secondary btn-xs" data-r-act="edit" data-id="' + attr(r.id) + '">修改</button>' +
          '<button type="button" class="btn btn-outline-danger btn-xs" data-r-act="del" data-id="' + attr(r.id) + '">删除</button>' +
        '</div></td></tr>';
    }).join('');
    box.innerHTML = '<div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th><th>角色名称</th><th>角色编码</th><th>描述</th><th>创建时间</th><th style="width:210px">操作</th></tr></thead><tbody>' + rows + '</tbody></table></div>';
    box.querySelectorAll('[data-r-act]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var id = Number(btn.getAttribute('data-id'));
        var role = state.roles.list.find(function (item) { return Number(item.id) === id; });
        if (!role) return;
        var act = btn.getAttribute('data-r-act');
        if (act === 'edit') API.guardedAction('role_mgr', 'edit', '修改', function () { openRoleFormModal(role); });
        else if (act === 'perms') API.guardedAction('role_mgr', 'assign_perm', '分配权限', function () { openAssignPermsModal(role); });
        else if (act === 'del') API.guardedAction('role_mgr', 'delete', '删除', async function () {
          var ok = await API.showConfirmModal({ title: '删除角色', message: '确定删除角色 “' + role.name + '” 吗？', detail: '删除后绑定该角色的用户将失去对应权限。', danger: true, confirmText: '确认删除' });
          if (!ok) return;
          var res = await API.roles.delete(role.id);
          if (res.code === 403) API.showPermissionDeniedModal({ menuCode: 'role_mgr', opCode: 'delete', opLabel: '删除', message: res.message });
          else if (!res.ok) API.toast(res.message || '删除失败', 'error');
          else { API.toast('角色已删除', 'success'); loadRoles(); loadOverview(); await refreshSession(); }
        });
      });
    });
  }

  async function openRoleFormModal(role) {
    var isEdit = !!role;
    var matrixHtml = '';
    var hasMatrix = false;
    if (!isEdit) {
      var mRes = await API.permission.matrix();
      if (mRes.ok && Array.isArray(mRes.value) && mRes.value.length) {
        hasMatrix = true;
        matrixHtml = '<div class="form-group" style="margin-top:10px"><label class="form-label">直接勾选初始权限矩阵（可选）</label>' + buildMatrixHtml(mRes.value, new Set(), 'roleNewMx') + '</div>';
      }
    }
    openModal({
      title: isEdit ? '修改角色：' + role.name : '新增角色',
      size: isEdit ? 'md' : 'lg',
      bodyHtml:
        '<div class="form-grid-2">' +
          '<div class="form-group"><label class="form-label">角色名称 <span class="req">*</span></label><input id="rfName" class="form-control" value="' + attr(isEdit ? role.name : '') + '" placeholder="如：文档审计员" /></div>' +
          '<div class="form-group"><label class="form-label">角色编码（留空自动生成）</label><input id="rfCode" class="form-control mono" value="' + attr(isEdit ? (role.code || '') : '') + '" placeholder="如：DOC_AUDITOR" /></div>' +
        '</div>' +
        '<div class="form-group"><label class="form-label">角色描述</label><input id="rfDesc" class="form-control" value="' + attr(isEdit ? (role.description || '') : '') + '" placeholder="简要描述该角色的权限职责" /></div>' +
        matrixHtml,
      onOpen: function (ctx) { if (hasMatrix) bindMatrixControls(ctx.el, 'roleNewMx'); },
      onConfirm: async function (ctx) {
        var name = ($('rfName').value || '').trim();
        if (!name) { ctx.setError('角色名称不能为空'); return; }
        var payload = { name: name, code: ($('rfCode').value || '').trim(), description: ($('rfDesc').value || '').trim() };
        if (isEdit) payload.id = role.id;
        else if (hasMatrix) payload.menuOperationIds = getCheckedMatrixIds(ctx.el, 'roleNewMx');
        ctx.setBusy(true, '保存中...');
        var res = isEdit ? await API.roles.update(payload) : await API.roles.add(payload);
        ctx.setBusy(false);
        if (res.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'role_mgr', opCode: isEdit ? 'edit' : 'add', opLabel: isEdit ? '修改' : '新增', message: res.message }); return; }
        if (!res.ok) { ctx.setError(res.message || '保存失败'); return; }
        ctx.close();
        API.toast(res.message || (isEdit ? '修改成功' : '新增成功'), 'success');
        loadRoles(isEdit ? state.roles.pageNum : 1);
        loadOverview();
        await refreshSession();
      }
    });
  }

  async function openAssignPermsModal(role) {
    var res = await API.roles.getPermissions(role.id);
    if (res.code === 403) { API.showPermissionDeniedModal({ menuCode: 'role_mgr', opCode: 'assign_perm', opLabel: '分配权限', message: res.message }); return; }
    if (!res.ok || !res.value) { API.toast(res.message || '获取角色权限失败', 'error'); return; }
    var owned = new Set((res.value.roleMenuOperationIds || []).map(Number));
    openModal({
      title: '分配权限：' + role.name + ' (' + role.code + ')',
      size: 'lg',
      bodyHtml: buildMatrixHtml(res.value.matrix || [], owned, 'roleAssignMx'),
      onOpen: function (ctx) { bindMatrixControls(ctx.el, 'roleAssignMx'); },
      onConfirm: async function (ctx) {
        var ids = getCheckedMatrixIds(ctx.el, 'roleAssignMx');
        ctx.setBusy(true, '保存中...');
        var r = await API.roles.assignPermissions(role.id, ids);
        ctx.setBusy(false);
        if (r.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'role_mgr', opCode: 'assign_perm', opLabel: '分配权限', message: r.message }); return; }
        if (!r.ok) { ctx.setError(r.message || '分配权限失败'); return; }
        ctx.close();
        API.toast('角色权限已更新（共 ' + ids.length + ' 项）', 'success');
        await refreshSession();
      }
    });
  }

  function bindRoleEvents() {
    var runSearch = function () { API.guardedAction('role_mgr', 'query', '查询', function () { state.roles.keyword = ($('roleKeyword').value || '').trim(); loadRoles(1); }); };
    if ($('roleSearchBtn')) $('roleSearchBtn').addEventListener('click', runSearch);
    if ($('roleKeyword')) $('roleKeyword').addEventListener('keydown', function (e) { if (e.key === 'Enter') runSearch(); });
    if ($('roleResetBtn')) $('roleResetBtn').addEventListener('click', function () { API.guardedAction('role_mgr', 'query', '查询', function () { $('roleKeyword').value = ''; state.roles.keyword = ''; loadRoles(1); }); });
    if ($('roleAddBtn')) $('roleAddBtn').addEventListener('click', function () { API.guardedAction('role_mgr', 'add', '新增', function () { openRoleFormModal(null); }); });
  }

  /* ==================== 功能菜单管理 (menu_mgr) ==================== */
  function flattenMenuTree(list) {
    var map = {}, roots = [], children = {};
    list.forEach(function (m) { map[Number(m.id)] = m; });
    list.forEach(function (m) {
      var pid = Number(m.parentId || 0);
      if (pid > 0 && map[pid]) { (children[pid] = children[pid] || []).push(m); }
      else roots.push(m);
    });
    var sortFn = function (a, b) { return (Number(a.sortOrder || 0) - Number(b.sortOrder || 0)) || (Number(a.id) - Number(b.id)); };
    var out = [];
    function walk(nodes, depth) {
      nodes.sort(sortFn).forEach(function (n) {
        out.push(Object.assign({}, n, { _depth: depth }));
        if (children[Number(n.id)]) walk(children[Number(n.id)], depth + 1);
      });
    }
    walk(roots, 0);
    return out;
  }

  async function loadMenus() {
    var box = $('menusTableContainer');
    if (!box) return;
    box.innerHTML = renderLoadingBox('正在加载功能菜单...');
    var res = await API.menus.list({ keyword: state.menus.keyword });
    if (res.code === 401) return;
    if (res.code === 403) { box.innerHTML = renderNoPermBox('menu_mgr', 'query'); return; }
    if (!res.ok || !Array.isArray(res.value)) { box.innerHTML = renderEmptyBox('加载失败', res.message || '无法获取菜单列表'); return; }
    state.menus.list = res.value;
    renderMenusTable(flattenMenuTree(res.value));
  }

  function renderMenusTable(list) {
    var box = $('menusTableContainer');
    if (!list.length) { box.innerHTML = renderEmptyBox('暂无菜单记录', '点击“新增菜单”添加目录或子菜单。'); return; }
    var rows = list.map(function (m) {
      var isRoot = m._depth === 0 && Number(m.parentId || 0) === 0;
      var indent = m._depth > 0 ? ' style="padding-left:' + (m._depth * 24) + 'px"' : '';
      var prefix = m._depth > 0 ? '<span class="menu-tree-branch">└─</span>' : '';
      var ops = Array.isArray(m.operations) ? m.operations : [];
      var opHtml = ops.length ? ops.map(function (o) { return '<span class="pill pill-cyan">' + esc(o.name || o.code) + '</span>'; }).join('') : '<span class="text-muted">未绑定</span>';
      return '<tr' + (isRoot ? ' class="menu-root-row"' : '') + '>' +
        '<td class="mono">' + esc(m.id) + '</td>' +
        '<td><div class="menu-tree-cell' + (m._depth > 0 ? ' menu-tree-child' : '') + '"' + indent + '>' + prefix + '<span>' + esc(m.name) + '</span></div></td>' +
        '<td><span class="pill pill-blue mono">' + esc(m.code) + '</span></td>' +
        '<td class="mono text-muted">' + esc(m.path || '—') + '</td>' +
        '<td>' + esc(m.sortOrder === undefined || m.sortOrder === null ? 0 : m.sortOrder) + '</td>' +
        '<td><div class="pill-list">' + opHtml + '</div></td>' +
        '<td><div class="row-actions">' +
          '<button type="button" class="btn btn-outline-primary btn-xs" data-m-act="ops" data-id="' + attr(m.id) + '">分配操作</button>' +
          '<button type="button" class="btn btn-secondary btn-xs" data-m-act="edit" data-id="' + attr(m.id) + '">修改</button>' +
          '<button type="button" class="btn btn-outline-danger btn-xs" data-m-act="del" data-id="' + attr(m.id) + '">删除</button>' +
        '</div></td></tr>';
    }).join('');
    box.innerHTML = '<div class="table-wrap"><table class="data-table"><thead><tr><th>ID</th><th>菜单名称（层级）</th><th>菜单编码</th><th>路由/路径</th><th>排序</th><th>已绑定操作</th><th style="width:210px">操作</th></tr></thead><tbody>' + rows + '</tbody></table></div>';
    box.querySelectorAll('[data-m-act]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var id = Number(btn.getAttribute('data-id'));
        var menu = state.menus.list.find(function (item) { return Number(item.id) === id; });
        if (!menu) return;
        var act = btn.getAttribute('data-m-act');
        if (act === 'edit') API.guardedAction('menu_mgr', 'edit', '修改', function () { openMenuFormModal(menu); });
        else if (act === 'ops') API.guardedAction('menu_mgr', 'assign_op', '分配操作', function () { openAssignOpsModal(menu); });
        else if (act === 'del') API.guardedAction('menu_mgr', 'delete', '删除', async function () {
          var ok = await API.showConfirmModal({ title: '删除菜单', message: '确定删除菜单 “' + menu.name + '” 吗？', detail: '其关联的操作绑定与角色权限可能一并受到影响。', danger: true, confirmText: '确认删除' });
          if (!ok) return;
          var r = await API.menus.delete(menu.id);
          if (r.code === 403) API.showPermissionDeniedModal({ menuCode: 'menu_mgr', opCode: 'delete', opLabel: '删除', message: r.message });
          else if (!r.ok) API.toast(r.message || '删除失败', 'error');
          else { API.toast('菜单已删除', 'success'); loadMenus(); loadOverview(); await refreshSession(); }
        });
      });
    });
  }

  function openMenuFormModal(menu) {
    var isEdit = !!menu;
    var parentOpts = '<option value="0">顶级目录（无父菜单）</option>' + state.menus.list
      .filter(function (m) { return !isEdit || Number(m.id) !== Number(menu.id); })
      .map(function (m) {
        var sel = isEdit && Number(menu.parentId || 0) === Number(m.id) ? ' selected' : '';
        return '<option value="' + attr(m.id) + '"' + sel + '>' + esc(m.name) + ' (' + esc(m.code) + ')</option>';
      }).join('');
    openModal({
      title: isEdit ? '修改菜单：' + menu.name : '新增菜单',
      size: 'md',
      bodyHtml:
        '<div class="form-grid-2">' +
          '<div class="form-group"><label class="form-label">菜单名称 <span class="req">*</span></label><input id="mfName" class="form-control" value="' + attr(isEdit ? menu.name : '') + '" placeholder="如：报表中心" /></div>' +
          '<div class="form-group"><label class="form-label">菜单编码 <span class="req">*</span></label><input id="mfCode" class="form-control mono" value="' + attr(isEdit ? menu.code : '') + '" placeholder="如：report_mgr" /></div>' +
          '<div class="form-group"><label class="form-label">父级菜单</label><select id="mfParent" class="form-select">' + parentOpts + '</select></div>' +
          '<div class="form-group"><label class="form-label">排序值</label><input id="mfSort" type="number" class="form-control" value="' + attr(isEdit ? (menu.sortOrder || 0) : 10) + '" /></div>' +
          '<div class="form-group"><label class="form-label">路由路径</label><input id="mfPath" class="form-control mono" value="' + attr(isEdit ? (menu.path || '') : '') + '" placeholder="如：/reports" /></div>' +
          '<div class="form-group"><label class="form-label">图标标识</label><input id="mfIcon" class="form-control" value="' + attr(isEdit ? (menu.icon || '') : '') + '" placeholder="可选" /></div>' +
        '</div>' +
        '<div class="form-group"><label class="form-label">备注</label><input id="mfRemark" class="form-control" value="' + attr(isEdit ? (menu.remark || '') : '') + '" /></div>',
      onConfirm: async function (ctx) {
        var name = ($('mfName').value || '').trim(), code = ($('mfCode').value || '').trim();
        if (!name || !code) { ctx.setError('菜单名称与编码不能为空'); return; }
        var payload = { name: name, code: code, parentId: Number($('mfParent').value || 0), sortOrder: Number($('mfSort').value || 0), path: ($('mfPath').value || '').trim(), icon: ($('mfIcon').value || '').trim(), remark: ($('mfRemark').value || '').trim() };
        if (isEdit) payload.id = menu.id;
        ctx.setBusy(true, '保存中...');
        var res = isEdit ? await API.menus.update(payload) : await API.menus.add(payload);
        ctx.setBusy(false);
        if (res.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'menu_mgr', opCode: isEdit ? 'edit' : 'add', opLabel: isEdit ? '修改' : '新增', message: res.message }); return; }
        if (!res.ok) { ctx.setError(res.message || '保存失败'); return; }
        ctx.close();
        API.toast(res.message || '保存成功', 'success');
        loadMenus();
        loadOverview();
        await refreshSession();
      }
    });
  }

  async function openAssignOpsModal(menu) {
    var res = await API.menus.getOperations(menu.id);
    if (res.code === 403) { API.showPermissionDeniedModal({ menuCode: 'menu_mgr', opCode: 'assign_op', opLabel: '分配操作', message: res.message }); return; }
    if (!res.ok || !res.value) { API.toast(res.message || '获取菜单操作失败', 'error'); return; }
    var allOps = Array.isArray(res.value.allOperations) ? res.value.allOperations : [];
    var assigned = new Set((res.value.assignedOperationIds || []).map(Number));
    var body = allOps.length
      ? '<div class="matrix-toolbar"><span class="text-muted" style="font-size:12.5px">为菜单 <strong>' + esc(menu.name) + '</strong> 绑定可用按钮操作：</span>' +
        '<div style="display:flex;gap:6px"><button type="button" class="btn btn-secondary btn-xs" id="moAllBtn">全选</button><button type="button" class="btn btn-secondary btn-xs" id="moNoneBtn">清空</button></div></div>' +
        '<div class="check-card-grid" id="assignOpsGrid">' + allOps.map(function (o) {
          var ck = assigned.has(Number(o.id));
          return '<label class="check-card' + (ck ? ' checked' : '') + '"><input type="checkbox" value="' + attr(o.id) + '"' + (ck ? ' checked' : '') + ' /><div class="check-card-body"><strong>' + esc(o.name) + '</strong><span class="mono">' + esc(o.code) + (o.description ? ' · ' + esc(o.description) : '') + '</span></div></label>';
        }).join('') + '</div>'
      : renderEmptyBox('暂无可用操作', '请先在“操作管理”中新增操作。');
    openModal({
      title: '分配操作：' + menu.name + ' (' + menu.code + ')',
      size: 'md',
      bodyHtml: body,
      onOpen: function (ctx) {
        var sync = function () { ctx.el.querySelectorAll('#assignOpsGrid .check-card').forEach(function (card) { card.classList.toggle('checked', card.querySelector('input').checked); }); };
        ctx.el.querySelectorAll('#assignOpsGrid input').forEach(function (cb) { cb.addEventListener('change', sync); });
        if ($('moAllBtn')) $('moAllBtn').addEventListener('click', function () { ctx.el.querySelectorAll('#assignOpsGrid input').forEach(function (c) { c.checked = true; }); sync(); });
        if ($('moNoneBtn')) $('moNoneBtn').addEventListener('click', function () { ctx.el.querySelectorAll('#assignOpsGrid input').forEach(function (c) { c.checked = false; }); sync(); });
      },
      onConfirm: async function (ctx) {
        var opIds = Array.from(ctx.el.querySelectorAll('#assignOpsGrid input:checked')).map(function (c) { return Number(c.value); });
        ctx.setBusy(true, '保存中...');
        var r = await API.menus.assignOperations(menu.id, opIds);
        ctx.setBusy(false);
        if (r.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'menu_mgr', opCode: 'assign_op', opLabel: '分配操作', message: r.message }); return; }
        if (!r.ok) { ctx.setError(r.message || '分配操作失败'); return; }
        ctx.close();
        API.toast('菜单操作绑定已更新', 'success');
        loadMenus();
        await refreshSession();
      }
    });
  }

  function bindMenuEvents() {
    var runSearch = function () { API.guardedAction('menu_mgr', 'query', '查询', function () { state.menus.keyword = ($('menuKeyword').value || '').trim(); loadMenus(); }); };
    if ($('menuSearchBtn')) $('menuSearchBtn').addEventListener('click', runSearch);
    if ($('menuKeyword')) $('menuKeyword').addEventListener('keydown', function (e) { if (e.key === 'Enter') runSearch(); });
    if ($('menuResetBtn')) $('menuResetBtn').addEventListener('click', function () { API.guardedAction('menu_mgr', 'query', '查询', function () { $('menuKeyword').value = ''; state.menus.keyword = ''; loadMenus(); }); });
    if ($('menuAddBtn')) $('menuAddBtn').addEventListener('click', function () { API.guardedAction('menu_mgr', 'add', '新增', function () { openMenuFormModal(null); }); });
  }

  /* ==================== 操作管理 (op_mgr) ==================== */
  async function loadOperations(pageNum) {
    if (pageNum) state.ops.pageNum = pageNum;
    var box = $('opsTableContainer');
    if (!box) return;
    box.innerHTML = renderLoadingBox('正在加载操作列表...');
    var res = await API.operations.list({ keyword: state.ops.keyword, pageNum: state.ops.pageNum, pageSize: state.ops.pageSize });
    if (res.code === 401) return;
    if (res.code === 403) { box.innerHTML = renderNoPermBox('op_mgr', 'query'); renderPagination('opsPagination', 1, 20, 0); return; }
    if (!res.ok || !res.value) { box.innerHTML = renderEmptyBox('加载失败', res.message || '无法获取操作列表'); return; }
    state.ops.list = Array.isArray(res.value.list) ? res.value.list : [];
    state.ops.total = res.value.total || 0;
    renderOperationsTable(state.ops.list);
    renderPagination('opsPagination', state.ops.pageNum, state.ops.pageSize, state.ops.total, function (p) { loadOperations(p); });
  }

  function renderOperationsTable(list) {
    var box = $('opsTableContainer');
    if (!list.length) { box.innerHTML = renderEmptyBox('暂无操作记录', '点击“新增操作”添加原子按钮操作。'); return; }
    var rows = list.map(function (o) {
      return '<tr><td class="mono">' + esc(o.id) + '</td><td class="fw-600">' + esc(o.name) + '</td>' +
        '<td><span class="pill pill-amber mono">' + esc(o.code) + '</span></td>' +
        '<td>' + esc(o.description || '—') + '</td>' +
        '<td><div class="row-actions">' +
          '<button type="button" class="btn btn-secondary btn-xs" data-o-act="edit" data-id="' + attr(o.id) + '">修改</button>' +
          '<button type="button" class="btn btn-outline-danger btn-xs" data-o-act="del" data-id="' + attr(o.id) + '">删除</button>' +
        '</div></td></tr>';
    }).join('');
    box.innerHTML = '<div class="table-wrap"><table class="data-table"><thead><tr><th style="width:72px">ID</th><th style="width:160px">操作名称</th><th style="width:180px">操作编码</th><th>描述</th><th style="width:150px">操作</th></tr></thead><tbody>' + rows + '</tbody></table></div>';
    box.querySelectorAll('[data-o-act]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var op = state.ops.list.find(function (item) { return Number(item.id) === Number(btn.getAttribute('data-id')); });
        if (!op) return;
        if (btn.getAttribute('data-o-act') === 'edit') API.guardedAction('op_mgr', 'edit', '修改', function () { openOpFormModal(op); });
        else API.guardedAction('op_mgr', 'delete', '删除', async function () {
          var ok = await API.showConfirmModal({ title: '删除操作', message: '确定删除操作 “' + op.name + '” 吗？', detail: '删除后菜单绑定与角色对应授权可能失效。', danger: true, confirmText: '确认删除' });
          if (!ok) return;
          var r = await API.operations.delete(op.id);
          if (r.code === 403) API.showPermissionDeniedModal({ menuCode: 'op_mgr', opCode: 'delete', opLabel: '删除', message: r.message });
          else if (!r.ok) API.toast(r.message || '删除失败', 'error');
          else { API.toast('操作已删除', 'success'); loadOperations(); await refreshSession(); }
        });
      });
    });
  }

  function openOpFormModal(op) {
    var isEdit = !!op;
    openModal({
      title: isEdit ? '修改操作：' + op.name : '新增操作',
      size: 'sm',
      bodyHtml:
        '<div class="form-group"><label class="form-label">操作名称 <span class="req">*</span></label><input id="ofName" class="form-control" value="' + attr(isEdit ? op.name : '') + '" placeholder="如：导出" /></div>' +
        '<div class="form-group"><label class="form-label">操作编码 <span class="req">*</span></label><input id="ofCode" class="form-control mono" value="' + attr(isEdit ? op.code : '') + '" placeholder="如：export" /></div>' +
        '<div class="form-group"><label class="form-label">描述</label><input id="ofDesc" class="form-control" value="' + attr(isEdit ? (op.description || '') : '') + '" placeholder="可选说明" /></div>',
      onConfirm: async function (ctx) {
        var name = ($('ofName').value || '').trim(), code = ($('ofCode').value || '').trim();
        if (!name || !code) { ctx.setError('操作名称与编码不能为空'); return; }
        var payload = { name: name, code: code, description: ($('ofDesc').value || '').trim() };
        if (isEdit) payload.id = op.id;
        ctx.setBusy(true, '保存中...');
        var res = isEdit ? await API.operations.update(payload) : await API.operations.add(payload);
        ctx.setBusy(false);
        if (res.code === 403) { ctx.close(); API.showPermissionDeniedModal({ menuCode: 'op_mgr', opCode: isEdit ? 'edit' : 'add', opLabel: isEdit ? '修改' : '新增', message: res.message }); return; }
        if (!res.ok) { ctx.setError(res.message || '保存失败'); return; }
        ctx.close();
        API.toast(res.message || '保存成功', 'success');
        loadOperations(isEdit ? state.ops.pageNum : 1);
        await refreshSession();
      }
    });
  }

  function bindOperationEvents() {
    var runSearch = function () { API.guardedAction('op_mgr', 'query', '查询', function () { state.ops.keyword = ($('opKeyword').value || '').trim(); loadOperations(1); }); };
    if ($('opSearchBtn')) $('opSearchBtn').addEventListener('click', runSearch);
    if ($('opKeyword')) $('opKeyword').addEventListener('keydown', function (e) { if (e.key === 'Enter') runSearch(); });
    if ($('opResetBtn')) $('opResetBtn').addEventListener('click', function () { API.guardedAction('op_mgr', 'query', '查询', function () { $('opKeyword').value = ''; state.ops.keyword = ''; loadOperations(1); }); });
    if ($('opAddBtn')) $('opAddBtn').addEventListener('click', function () { API.guardedAction('op_mgr', 'add', '新增', function () { openOpFormModal(null); }); });
  }

  /* ==================== 业务文档演示工作台 ==================== */
  function nowTimeStr() {
    var d = new Date();
    return [d.getHours(), d.getMinutes(), d.getSeconds()].map(function (n) { return n < 10 ? '0' + n : String(n); }).join(':');
  }

  function renderAuditLogs() {
    var listEl = $('auditLogList');
    var allow = 0, deny = 0;
    state.auditLogs.forEach(function (l) { if (l.allowed) allow++; else deny++; });
    if ($('auditAllowCount')) $('auditAllowCount').textContent = '允许 ' + allow;
    if ($('auditDenyCount')) $('auditDenyCount').textContent = '拦截 ' + deny;
    if (!listEl) return;
    if (!state.auditLogs.length) {
      listEl.innerHTML = '<div class="state-box" style="padding:28px 16px"><h4>暂无审计记录</h4><p>点击上方任意业务文档按钮即可实时触发后端权限校验并在此生成审计日志。</p></div>';
      return;
    }
    listEl.innerHTML = state.auditLogs.map(function (l) {
      var badge = l.allowed ? '<span class="pill pill-green">允许</span>' : '<span class="pill pill-red">拦截 403</span>';
      return '<div class="audit-row ' + (l.allowed ? 'allow' : 'deny') + '">' +
        '<span class="audit-time">' + esc(l.time) + '</span>' +
        badge +
        '<span class="audit-perm">' + esc(l.menuCode + ':' + l.opCode) + '</span>' +
        '<span><strong>' + esc(l.operator) + '</strong> · ' + esc(l.message) + '</span>' +
        '<span class="text-muted" style="font-size:12px">' + esc(l.targetName) + '</span>' +
      '</div>';
    }).join('');
  }

  function addAuditLog(entry) {
    state.auditLogs.unshift(entry);
    if (state.auditLogs.length > 60) state.auditLogs.length = 60;
    renderAuditLogs();
  }

  function bindWorkbenchEvents() {
    document.querySelectorAll('.doc-action-btn').forEach(function (btn) {
      btn.addEventListener('click', async function () {
        var menuCode = btn.getAttribute('data-demo-menu');
        var opCode = btn.getAttribute('data-demo-op');
        var opLabel = btn.getAttribute('data-demo-label') || opCode;
        var targetName = (($('docTargetInput') && $('docTargetInput').value) || '').trim() || '未命名文档';
        var session = API.getCurrentSession();
        var operator = (session.user && session.user.username) || '未知用户';
        btn.disabled = true;
        var res = await API.permission.demoExec(menuCode, opCode, targetName);
        btn.disabled = false;
        if (res.code === 401) return;
        if (res.code === 403) {
          addAuditLog({ time: nowTimeStr(), allowed: false, menuCode: menuCode, opCode: opCode, operator: operator, targetName: targetName, message: res.message || '无此权限' });
          API.showPermissionDeniedModal({ menuCode: menuCode, opCode: opCode, opLabel: opLabel, message: res.message || '无此权限' });
          return;
        }
        if (!res.ok) {
          API.toast(res.message || '操作执行失败', 'error');
          return;
        }
        var msg = res.message || ('已允许执行 [' + menuCode + ':' + opCode + ']');
        addAuditLog({ time: nowTimeStr(), allowed: true, menuCode: menuCode, opCode: opCode, operator: (res.value && res.value.operator) || operator, targetName: targetName, message: msg });
        API.toast(msg, 'success', 3200);
      });
    });
    if ($('clearAuditBtn')) $('clearAuditBtn').addEventListener('click', function () { state.auditLogs = []; renderAuditLogs(); API.toast('审计日志已清空', 'info'); });
  }

  /* ==================== DeepSeek 智能助手 ==================== */
  function renderSafeMarkdown(raw) {
    var safe = esc(raw || '');
    var codeBlocks = [];
    safe = safe.replace(/```[\s\S]*?```/g, function (match) {
      var inner = match.replace(/^```[^\n]*\n?/, '').replace(/```$/, '');
      codeBlocks.push('<pre>' + inner + '</pre>');
      return '@@CODEBLOCK_' + (codeBlocks.length - 1) + '@@';
    });
    var inlineFmt = function (line) {
      return line
        .replace(/`([^`]+)`/g, '<code>$1</code>')
        .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
    };
    var lines = safe.split(/\r?\n/);
    var out = [], inList = false;
    lines.forEach(function (line) {
      var bullet = line.match(/^\s*(?:[-*•]|\d+\.)\s+(.*)$/);
      if (bullet) {
        if (!inList) { out.push('<ul>'); inList = true; }
        out.push('<li>' + inlineFmt(bullet[1]) + '</li>');
      } else {
        if (inList) { out.push('</ul>'); inList = false; }
        if (line.indexOf('@@CODEBLOCK_') === 0) out.push(line);
        else if (line.trim() === '') out.push('<div style="height:6px"></div>');
        else out.push('<div>' + inlineFmt(line) + '</div>');
      }
    });
    if (inList) out.push('</ul>');
    return out.join('').replace(/@@CODEBLOCK_(\d+)@@/g, function (_, idx) { return codeBlocks[Number(idx)] || ''; });
  }

  function updateAiBadges(cfgOrRes) {
    var data = cfgOrRes || state.aiConfig || {};
    var modeBadge = $('aiModeBadge'), modelBadge = $('aiModelBadge'), authorHint = $('aiAuthorHint');
    if (modeBadge) {
      var isApi = data.mode === 'deepseek-api' || (data.mode === undefined && data.hasApiKey === true);
      modeBadge.className = 'pill ' + (isApi ? 'pill-green' : 'pill-amber');
      modeBadge.textContent = isApi ? 'DeepSeek 在线模式' : '本地知识库模式';
    }
    if (modelBadge) modelBadge.textContent = data.model || 'deepseek-chat';
    if (authorHint) {
      var parts = [];
      if (data.authorName) parts.push('作者：' + data.authorName);
      if (data.className) parts.push(data.className);
      authorHint.textContent = parts.length ? parts.join(' · ') : '尚未配置作者姓名（可点击右侧配置）';
    }
  }

  function appendChatMessage(role, text, metaText) {
    var wrap = $('chatMessages');
    if (!wrap) return null;
    var row = document.createElement('div');
    row.className = 'msg-row ' + role;
    var avatar = role === 'assistant' ? 'AI' : ((API.getCurrentSession().user && API.getCurrentSession().user.username) || '我').charAt(0).toUpperCase();
    var body = role === 'assistant' ? renderSafeMarkdown(text) : esc(text).replace(/\r?\n/g, '<br>');
    row.innerHTML = '<div class="msg-avatar">' + esc(avatar) + '</div><div><div class="msg-bubble">' + body + '</div>' + (metaText ? '<div class="msg-meta">' + esc(metaText) + '</div>' : '') + '</div>';
    wrap.appendChild(row);
    wrap.scrollTop = wrap.scrollHeight;
    return row;
  }

  function ensureChatWelcome() {
    if (state.chatInited) return;
    state.chatInited = true;
    var wrap = $('chatMessages');
    if (wrap) wrap.innerHTML = '';
    appendChatMessage('assistant', '您好！我是 **通用用户权限系统 (RBAC)** 的 DeepSeek 智能助手。\n您可以直接点击下方快捷提问，或输入关于：\n- 作者姓名、班级、学号与指导教师\n- 系统全部 11 项核心功能\n- JavaEE MVC 体系结构与泛型 `IDAO<T, TID>` / `Result<T>` 设计', '系统就绪 · ' + nowTimeStr());
  }

  async function loadAiConfig() {
    var res = await API.ai.getConfig();
    if (res.ok && res.value) { state.aiConfig = res.value; updateAiBadges(res.value); }
    return res;
  }

  async function sendChatMessage(rawText) {
    var input = $('chatInput'), btn = $('chatSendBtn');
    var q = (rawText !== undefined ? rawText : (input ? input.value : '')).trim();
    if (!q || state.chatBusy) return;
    ensureChatWelcome();
    if (input) { input.value = ''; input.style.height = 'auto'; }
    appendChatMessage('user', q, nowTimeStr());
    state.chatBusy = true;
    if (btn) btn.disabled = true;
    var pending = appendChatMessage('assistant', '正在思考并检索知识库...', '请求中...');
    var res = await API.ai.chat(q);
    state.chatBusy = false;
    if (btn) btn.disabled = false;
    if (pending && pending.parentNode) pending.parentNode.removeChild(pending);
    if (res.code === 401) return;
    if (!res.ok || !res.value) {
      appendChatMessage('assistant', '抱歉，本次问答请求失败：' + (res.message || '请稍后重试。'), '错误 · ' + nowTimeStr());
      return;
    }
    var val = res.value;
    updateAiBadges({ mode: val.mode, model: val.model, authorName: val.authorName, className: state.aiConfig && state.aiConfig.className });
    var modeText = val.mode === 'deepseek-api' ? 'DeepSeek 在线 API' : '本地知识库兜底';
    appendChatMessage('assistant', val.answer || '（未返回内容）', modeText + ' · ' + (val.model || '') + ' · ' + nowTimeStr());
  }

  function bindAssistantEvents() {
    document.querySelectorAll('.prompt-chip').forEach(function (chip) {
      chip.addEventListener('click', function () { sendChatMessage(chip.getAttribute('data-prompt') || chip.textContent); });
    });
    if ($('chatSendBtn')) $('chatSendBtn').addEventListener('click', function () { sendChatMessage(); });
    if ($('chatInput')) {
      $('chatInput').addEventListener('keydown', function (e) {
        if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); sendChatMessage(); }
      });
    }
    if ($('chatClearBtn')) $('chatClearBtn').addEventListener('click', function () {
      state.chatInited = false;
      ensureChatWelcome();
      API.toast('对话已清空', 'info');
    });
    if ($('chatOpenConfigBtn')) $('chatOpenConfigBtn').addEventListener('click', openAiConfigModal);
  }

  /* ==================== 作者与 DeepSeek 配置弹窗 ==================== */
  async function openAiConfigModal() {
    var res = await loadAiConfig();
    var cfg = (res.ok && res.value) ? res.value : (state.aiConfig || {});
    openModal({
      title: '作者信息与 DeepSeek API 配置',
      size: 'md',
      confirmText: '保存并即时生效',
      bodyHtml:
        '<div class="form-grid-2">' +
          '<div class="form-group"><label class="form-label">作者姓名</label><input id="cfgAuthor" class="form-control" value="' + attr(cfg.authorName || '') + '" placeholder="请输入姓名" /></div>' +
          '<div class="form-group"><label class="form-label">班级 / 专业</label><input id="cfgClass" class="form-control" value="' + attr(cfg.className || '') + '" placeholder="如：软件2301" /></div>' +
          '<div class="form-group"><label class="form-label">学号</label><input id="cfgStudentId" class="form-control mono" value="' + attr(cfg.studentId || '') + '" placeholder="请输入学号" /></div>' +
          '<div class="form-group"><label class="form-label">指导教师</label><input id="cfgTeacher" class="form-control" value="' + attr(cfg.teacher || '张小勤') + '" placeholder="默认：张小勤" /></div>' +
        '</div>' +
        '<div class="form-group"><label class="form-label">DeepSeek API URL</label><input id="cfgApiUrl" class="form-control mono" value="' + attr(cfg.apiUrl || 'https://api.deepseek.com/chat/completions') + '" /></div>' +
        '<div class="form-grid-2">' +
          '<div class="form-group"><label class="form-label">模型名称</label><input id="cfgModel" class="form-control mono" value="' + attr(cfg.model || 'deepseek-chat') + '" /></div>' +
          '<div class="form-group"><label class="form-label">API Key ' + (cfg.hasApiKey ? '<span class="pill pill-green">已保存</span>' : '<span class="pill pill-amber">未配置</span>') + '</label><input id="cfgApiKey" type="password" class="form-control mono" placeholder="' + attr(cfg.apiKeyMasked || '留空则保留原 Key 或使用本地知识库') + '" /></div>' +
        '</div>' +
        '<label class="check-pill" style="margin-top:2px"><input type="checkbox" id="cfgClearKey" /><span>清空已保存的 API Key（切换回纯本地知识库模式）</span></label>' +
        '<div class="form-hint" style="margin-top:8px">说明：若 API Key 留空或包含脱敏掩码 <span class="mono">****</span>，保存时不会覆盖原有密钥；配置保存在后端 <span class="mono">config/app.properties</span> 并即时生效。</div>',
      onOpen: function (ctx) {
        var clr = $('cfgClearKey');
        if (clr) clr.addEventListener('change', function () { clr.closest('.check-pill').classList.toggle('checked', clr.checked); });
      },
      onConfirm: async function (ctx) {
        var rawKey = ($('cfgApiKey').value || '').trim();
        var clearKey = !!($('cfgClearKey') && $('cfgClearKey').checked);
        var payload = {
          authorName: ($('cfgAuthor').value || '').trim(),
          className: ($('cfgClass').value || '').trim(),
          studentId: ($('cfgStudentId').value || '').trim(),
          teacher: ($('cfgTeacher').value || '').trim(),
          apiUrl: ($('cfgApiUrl').value || '').trim(),
          model: ($('cfgModel').value || '').trim(),
          clearApiKey: clearKey
        };
        if (!clearKey && rawKey && rawKey.indexOf('****') === -1) payload.apiKey = rawKey;
        ctx.setBusy(true, '保存中...');
        var r = await API.ai.saveConfig(payload);
        ctx.setBusy(false);
        if (!r.ok) { ctx.setError(r.message || '保存配置失败'); return; }
        state.aiConfig = r.value || payload;
        updateAiBadges(state.aiConfig);
        ctx.close();
        API.toast(r.message || '配置已保存并即时生效', 'success');
      }
    });
  }

  /* ==================== 全局事件绑定与启动 ==================== */
  function bindGlobalEvents() {
    document.querySelectorAll('.nav-item[data-view]').forEach(function (btn) {
      btn.addEventListener('click', function () { switchView(btn.getAttribute('data-view')); });
    });
    document.querySelectorAll('[data-jump]').forEach(function (btn) {
      btn.addEventListener('click', function () { switchView(btn.getAttribute('data-jump')); });
    });
    if ($('mobileMenuBtn')) $('mobileMenuBtn').addEventListener('click', function () { setMobileSidebar(!$('sidebar').classList.contains('open')); });
    if ($('sidebarOverlay')) $('sidebarOverlay').addEventListener('click', function () { setMobileSidebar(false); });
    if ($('refreshMeBtn')) $('refreshMeBtn').addEventListener('click', async function () {
      var ok = await refreshSession();
      if (ok) { loadOverview(); API.toast('当前用户权限态已刷新', 'success'); }
    });
    if ($('topAssistantBtn')) $('topAssistantBtn').addEventListener('click', function () { switchView('assistant'); });
    if ($('topAiConfigBtn')) $('topAiConfigBtn').addEventListener('click', openAiConfigModal);
    if ($('topLogoutBtn')) $('topLogoutBtn').addEventListener('click', async function () {
      var ok = await API.showConfirmModal({ title: '切换账号 / 退出登录', message: '确定退出当前账号并返回登录页吗？', confirmText: '退出登录' });
      if (!ok) return;
      await API.auth.logout();
      API.redirectToLogin();
    });
  }

  async function init() {
    bindGlobalEvents();
    bindUserEvents();
    bindRoleEvents();
    bindMenuEvents();
    bindOperationEvents();
    bindWorkbenchEvents();
    bindAssistantEvents();
    var ok = await refreshSession();
    if (!ok) return;
    loadOverview();
    loadAiConfig();
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
