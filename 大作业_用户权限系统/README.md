# 通用用户权限系统（RBAC）

《软件设计与体系结构》课程大作业——基于 **Java 8 + JavaEE Servlet/Filter + 内嵌 Apache Tomcat 9.0.96 + SQLite（兼容 MySQL 8）** 的经典分层 MVC 通用用户权限系统，遵循“修改后的 JSP 2 模型”（纯静态 HTML5/CSS3/原生 ES6 Fetch JSON 前后端分离，零外网依赖）。

## 一、核心功能与架构亮点

- **RBAC 7 张核心数据表**：`sys_user`、`sys_role`、`sys_menu`、`sys_operation`、`sys_user_role`、`sys_menu_operation`、`sys_role_permission`（默认启用 `PRAGMA foreign_keys = ON` 与联合唯一约束）。
- **11 项核心功能**：用户管理、角色管理、功能菜单管理、操作（按钮）管理、菜单分配操作（增量事务更新，避免级联误删角色已有权限）、角色分配权限、用户分配角色、登录与 Session 会话管理、按钮级 RBAC 实时鉴权（前端 `guardedAction` + 后端五表 `INNER JOIN` 强校验）、业务文档工作台权限验证、DeepSeek 智能问答助手（支持在线 API 与本地知识库自动降级）。
- **泛型与统一响应契约**：`IDAO<T, TID>`、`BaseDAO<T, TID>`、`Result<T>`（`success/code/message/value/exception`）、`PageResult<T>`。
- **39 个 Java 类单向无环分层**：`com.ecust.rights.{filter, controller, service, dao, model, utility}` + 根包 `MainApplication`。
- **完整设计文档与图件**：`docs/diagrams/` 内含全部 16 张高清国标 UML 矢量图 PNG 与 5 张实景 UI 截图（共 21 张）。

## 二、快速启动（Windows 开箱即用）

### 1. 运行环境要求
- **仅运行演示**：Windows + **JRE / JDK 8+**（已将 `java` 加入系统 `PATH`），无需安装 MySQL，无需部署独立 Tomcat。
- **重新编译源码**：需安装 **JDK 8+**（含 `javac`）。

### 2. 启动步骤
1. 若修改过 `src/` 下 Java 源码，请先双击运行 **`build.bat`**（自动使用 UTF-8 将全部 39 个 Java 类编译至 `bin/`）。
2. 双击运行 **`start.bat`**（底层执行 `java -Dfile.encoding=UTF-8 -Dorg.sqlite.tmpdir=data/sqlite-tmp -cp "bin;lib/*" com.ecust.rights.MainApplication`）。
3. 看到控制台打印 `通用用户权限系统（RBAC）已启动` 后，打开浏览器访问：
   - **系统入口**：`http://localhost:8088/`
   - **健康检查**：`http://localhost:8088/api/health`
4. 可选端口参数：在命令行运行 `start.bat 9090` 即可改用自定义端口启动。

### 3. 默认演示账号（密码均为 `123456`）

| 用户名 | 密码 | 角色 | 默认权限范围 |
| :--- | :--- | :--- | :--- |
| `admin` | `123456` | 超级管理员 (`ADMIN`) | 全部 26 项菜单-操作权限 |
| `permadmin` | `123456` | 权限管理员 (`PERM_ADMIN`) | 用户查询/分配角色、角色查询/分配权限（4 项） |
| `zhangsan` | `123456` | 普通用户 (`NORMAL_USER`) | 文档打开/查询、用户列表查询（3 项） |

> 安全保护：系统内置禁止删除 `admin` 账号及禁止删除当前登录自身账号，避免误操作锁死系统。

## 三、切换至 MySQL 8

1. 在 MySQL 8 实例中执行 **`sql/schema_mysql.sql`**（自动创建 `rights_db`、7 张 InnoDB 表及预置演示数据）。
2. 下载 `mysql-connector-j-*.jar` 并放入 **`lib/`** 目录。
3. 打开 **`config/db.properties`**，注释 SQLite 四行，取消 MySQL 五行注释并填入实际账号密码：
   ```properties
   db.driver=com.mysql.cj.jdbc.Driver
   db.url=jdbc:mysql://127.0.0.1:3306/rights_db?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai
   db.username=root
   db.password=123456
   db.type=mysql
   ```
4. 重启 `start.bat` 即可无缝切换。

## 四、修改作者姓名与 DeepSeek API Key

提供两种方式（**均即时生效，无需重启**）：

1. **界面可视化配置（推荐）**：进入系统后点击右上角 **“作者与 DeepSeek 配置”**，填写作者姓名、班级、学号（指导教师默认 `张小勤`）及可选 `deepseek.apiKey` 后保存。API Key 返回前端时自动脱敏掩码显示（如 `sk-****xxxx`），避免覆盖。
2. **配置文件直接修改**：用 UTF-8 编辑器修改 **`config/app.properties`**：
   ```properties
   author.name=你的真实姓名
   author.className=你的班级
   author.studentId=你的学号
   author.teacher=张小勤
   deepseek.apiUrl=https://api.deepseek.com/chat/completions
   deepseek.model=deepseek-chat
   deepseek.apiKey=
   ```
   > `deepseek.apiKey` 留空或网络不通时，系统自动切换至内置本地知识库兜底（`local-fallback`），确保现场验收回答零失败。

## 五、3 分钟现场验收演示脚本（严格对照 6 项评分点）

| 时间 | 对应评分点 | 操作步骤 | 预期展示效果 |
| :--- | :--- | :--- | :--- |
| 0:00–0:20 | 启动与登录 | 双击 `start.bat`，浏览器打开 `http://localhost:8088/`，使用 `admin / 123456` 登录 | 进入 RBAC 工作台，展示左侧导航与顶部当前身份 |
| 0:20–0:45 | **（1）添加用户（10分）** | 点击“用户管理” → “新增用户”，添加 `demo_user`（默认密码 `123456`） | 列表立即出现新用户，后端返回 `Result<User>` |
| 0:45–1:15 | **（2）添加角色（10分）** | 点击“角色管理” → “新增角色”，创建“文档审核员”(`DOC_REVIEWER`)，在权限矩阵仅勾选 **文档打开与查询：打开 / 查询 / 打印** | 新角色创建成功，权限绑定精确写入 `sys_role_permission` |
| 1:15–1:35 | **（3）给用户分配角色（20分）** | 回到“用户管理”，点击 `demo_user` 行“分配角色”，勾选“文档审核员”并保存 | 事务性写入 `sys_user_role`，用户行显示新角色标签 |
| 1:35–2:15 | **（4）用户以新角色执行功能（20分）** | 退出后改用 `demo_user / 123456` 登录 → 进入“业务文档工作台”：① 点击 **打印**；② 点击 **删除/新建** 或在用户管理点击 **新增** | ① 打印允许并展示绿色审计成功回执（HTTP 200）；② 无权按钮依然可见，点击后居中弹出红色警示窗 **「无此权限」**（HTTP 403） |
| 2:15–2:40 | **（5）系统体系结构（39分）** | 结合实验报告展示 ER 图、两层用例图、活动图、39 类最终类图（重点说明泛型 `IDAO<T,TID>` 与 `Result<T>`）、包图、目录树与部署图 | 阐明 MVC 分层解耦、修改后的 JSP 2 模型与服务端强鉴权 |
| 2:40–3:00 | **（6）DeepSeek 功能（1分）** | 点击右上角/侧栏 **“DeepSeek 智能助手”**，依次提问：`作者名字是什么？`、`系统有哪些功能？` | 秒级返回真实配置的作者姓名及全部 11 项核心功能说明 |

## 六、目录速览

```text
大作业_用户权限系统/
├── build.bat / start.bat        # UTF-8 编译与一键启动脚本
├── config/                      # app.properties（作者/DeepSeek）、db.properties（数据库）
├── sql/                         # schema_sqlite.sql、schema_mysql.sql
├── lib/                         # Tomcat 9 嵌入式 JAR、sqlite-jdbc、gson、slf4j
├── data/                        # 运行时自动生成的 rights.db 与临时目录
├── src/com/ecust/rights/        # 39 个 Java 源码（filter/controller/service/dao/model/utility）
├── bin/                         # javac 编译输出字节码
├── web/                         # login.html、index.html、css/style.css、js/api.js、js/app.js、WEB-INF/web.xml
└── docs/diagrams/               # 16 张高清 UML 图 + 5 张实景 UI 截图（共 21 张）
```
