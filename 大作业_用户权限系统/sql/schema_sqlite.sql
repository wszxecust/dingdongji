-- 通用用户权限系统 (RBAC) SQLite 建表与预置演示数据脚本
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS sys_user (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    username    VARCHAR(50)  NOT NULL UNIQUE,
    password    VARCHAR(100) NOT NULL,
    email       VARCHAR(100) DEFAULT '',
    phone       VARCHAR(30)  DEFAULT '',
    status      INTEGER      NOT NULL DEFAULT 1,
    remark      VARCHAR(255) DEFAULT '',
    create_time DATETIME     DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS sys_role (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        VARCHAR(50)  NOT NULL UNIQUE,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    description VARCHAR(255) DEFAULT '',
    create_time DATETIME     DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS sys_menu (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        VARCHAR(50)  NOT NULL,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    parent_id   INTEGER      NOT NULL DEFAULT 0,
    path        VARCHAR(100) DEFAULT '',
    icon        VARCHAR(50)  DEFAULT '',
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    remark      VARCHAR(255) DEFAULT ''
);

CREATE TABLE IF NOT EXISTS sys_operation (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        VARCHAR(50)  NOT NULL,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    description VARCHAR(255) DEFAULT ''
);

CREATE TABLE IF NOT EXISTS sys_menu_operation (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    menu_id      INTEGER NOT NULL,
    operation_id INTEGER NOT NULL,
    UNIQUE(menu_id, operation_id),
    FOREIGN KEY (menu_id)      REFERENCES sys_menu(id)      ON DELETE CASCADE,
    FOREIGN KEY (operation_id) REFERENCES sys_operation(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS sys_role_permission (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    role_id           INTEGER NOT NULL,
    menu_operation_id INTEGER NOT NULL,
    UNIQUE(role_id, menu_operation_id),
    FOREIGN KEY (role_id)           REFERENCES sys_role(id)           ON DELETE CASCADE,
    FOREIGN KEY (menu_operation_id) REFERENCES sys_menu_operation(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS sys_user_role (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    role_id INTEGER NOT NULL,
    UNIQUE(user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES sys_role(id) ON DELETE CASCADE
);

-- === 预置功能菜单 ===
INSERT OR IGNORE INTO sys_menu (id, name, code, parent_id, path, icon, sort_order, remark) VALUES
(1, '系统管理',         'sys_root',   0, '',           'settings',  1, '顶级目录：权限系统核心管理'),
(2, '用户管理',         'user_mgr',   1, '#users',     'users',     1, '用户增删改查及分配角色'),
(3, '角色管理',         'role_mgr',   1, '#roles',     'shield',    2, '角色增删改查及分配权限'),
(4, '功能菜单管理',     'menu_mgr',   1, '#menus',     'menu',      3, '菜单增删改查及分配操作'),
(5, '操作管理',         'op_mgr',     1, '#ops',       'sliders',   4, '操作按钮增删改查'),
(6, '业务文档工作台',   'doc_biz',    0, '',           'folder',    2, '顶级目录：业务按钮权限验证演示'),
(7, '文档打开与查询',   'doc_open',   6, '#workbench', 'file-text', 1, '演示打开、查询、打印等按钮权限'),
(8, '文档新建与打印',   'doc_create', 6, '#workbench', 'file-plus', 2, '演示新建、修改、删除、打印等按钮权限');

-- === 预置操作（按钮） ===
INSERT OR IGNORE INTO sys_operation (id, name, code, description) VALUES
(1,  '查询',     'query',       '查询/列表查看操作'),
(2,  '新增',     'add',         '新增记录操作'),
(3,  '修改',     'edit',        '修改记录操作'),
(4,  '删除',     'delete',      '删除记录操作'),
(5,  '分配角色', 'assign_role', '为用户分配角色'),
(6,  '分配权限', 'assign_perm', '为角色分配菜单操作权限'),
(7,  '分配操作', 'assign_op',   '为功能菜单绑定可用操作'),
(8,  '打开',     'open',        '打开业务文档'),
(9,  '新建',     'create',      '新建业务文档'),
(10, '打印',     'print',       '打印业务文档');

-- === 预置菜单-操作绑定 ===
-- user_mgr (2): query(1), add(2), edit(3), delete(4), assign_role(5)
INSERT OR IGNORE INTO sys_menu_operation (id, menu_id, operation_id) VALUES
(1,  2, 1), (2,  2, 2), (3,  2, 3), (4,  2, 4), (5,  2, 5),
-- role_mgr (3): query(1), add(2), edit(3), delete(4), assign_perm(6)
(6,  3, 1), (7,  3, 2), (8,  3, 3), (9,  3, 4), (10, 3, 6),
-- menu_mgr (4): query(1), add(2), edit(3), delete(4), assign_op(7)
(11, 4, 1), (12, 4, 2), (13, 4, 3), (14, 4, 4), (15, 4, 7),
-- op_mgr (5): query(1), add(2), edit(3), delete(4)
(16, 5, 1), (17, 5, 2), (18, 5, 3), (19, 5, 4),
-- doc_open (7): open(8), query(1), print(10)
(20, 7, 8), (21, 7, 1), (22, 7, 10),
-- doc_create (8): create(9), edit(3), delete(4), print(10)
(23, 8, 9), (24, 8, 3), (25, 8, 4), (26, 8, 10);

-- === 预置角色 ===
INSERT OR IGNORE INTO sys_role (id, name, code, description) VALUES
(1, '超级管理员', 'ADMIN',       '拥有系统全部菜单与操作按钮权限'),
(2, '权限管理员', 'PERM_ADMIN',  '负责查看用户并分配角色、查看角色并分配权限'),
(3, '普通用户',   'NORMAL_USER', '仅拥有文档打开/查询及用户列表查询权限');

-- === 预置角色-权限关联 ===
-- 1 超级管理员：全部 26 项 menu_operation
INSERT OR IGNORE INTO sys_role_permission (role_id, menu_operation_id) VALUES
(1,1),(1,2),(1,3),(1,4),(1,5),
(1,6),(1,7),(1,8),(1,9),(1,10),
(1,11),(1,12),(1,13),(1,14),(1,15),
(1,16),(1,17),(1,18),(1,19),
(1,20),(1,21),(1,22),
(1,23),(1,24),(1,25),(1,26);

-- 2 权限管理员：user_mgr(query=1, assign_role=5) + role_mgr(query=6, assign_perm=10)
INSERT OR IGNORE INTO sys_role_permission (role_id, menu_operation_id) VALUES
(2,1),(2,5),(2,6),(2,10);

-- 3 普通用户：doc_open(open=20, query=21) + user_mgr(query=1)
INSERT OR IGNORE INTO sys_role_permission (role_id, menu_operation_id) VALUES
(3,20),(3,21),(3,1);

-- === 预置用户 ===
INSERT OR IGNORE INTO sys_user (id, username, password, email, phone, status, remark) VALUES
(1, 'admin',     '123456', 'admin@ecust.edu.cn',     '13800000001', 1, '系统内置超级管理员'),
(2, 'permadmin', '123456', 'permadmin@ecust.edu.cn', '13800000002', 1, '系统内置权限管理员'),
(3, 'zhangsan',  '123456', 'zhangsan@ecust.edu.cn',  '13800000003', 1, '系统内置普通用户');

-- === 预置用户-角色关联 ===
INSERT OR IGNORE INTO sys_user_role (user_id, role_id) VALUES
(1, 1),
(2, 2),
(3, 3);
