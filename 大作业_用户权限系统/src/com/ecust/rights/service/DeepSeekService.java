package com.ecust.rights.service;

import com.ecust.rights.utility.ConfigUtil;
import com.ecust.rights.utility.JsonUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * DeepSeek 智能问答服务（支持真实 API 调用与本地知识库零失败降级）
 */
public class DeepSeekService {

    public static final String KEY_AUTHOR_NAME = "author.name";
    public static final String KEY_AUTHOR_CLASS = "author.className";
    public static final String KEY_AUTHOR_STUDENT_ID = "author.studentId";
    public static final String KEY_AUTHOR_TEACHER = "author.teacher";
    public static final String KEY_API_URL = "deepseek.apiUrl";
    public static final String KEY_MODEL = "deepseek.model";
    public static final String KEY_API_KEY = "deepseek.apiKey";

    private static final String DEFAULT_API_URL = "https://api.deepseek.com/chat/completions";
    private static final String DEFAULT_MODEL = "deepseek-chat";
    private static final String DEFAULT_TEACHER = "张小勤";

    public Map<String, Object> ask(String question) {
        Properties config = safeLoadConfig();
        String authorName = getConfig(config, KEY_AUTHOR_NAME, "未配置作者姓名");
        String className = getConfig(config, KEY_AUTHOR_CLASS, "软件工程");
        String studentId = getConfig(config, KEY_AUTHOR_STUDENT_ID, "未配置学号");
        String teacher = getConfig(config, KEY_AUTHOR_TEACHER, DEFAULT_TEACHER);
        String apiUrl = getConfig(config, KEY_API_URL, DEFAULT_API_URL);
        String model = getConfig(config, KEY_MODEL, DEFAULT_MODEL);
        String apiKey = getConfig(config, KEY_API_KEY, "");

        String q = question == null ? "" : question.trim();
        if (q.isEmpty()) {
            q = "请介绍本系统的作者、架构与全部核心功能";
        }

        if (!apiKey.isEmpty()) {
            try {
                String systemPrompt = buildSystemPrompt(authorName, className, studentId, teacher);
                String apiAnswer = callDeepSeekApi(apiUrl, model, apiKey, systemPrompt, q);
                if (apiAnswer != null && !apiAnswer.trim().isEmpty()) {
                    Map<String, Object> res = new LinkedHashMap<String, Object>();
                    res.put("answer", apiAnswer.trim());
                    res.put("mode", "deepseek-api");
                    res.put("model", model);
                    res.put("authorName", authorName);
                    return res;
                }
            } catch (Exception e) {
                String fallback = buildLocalFallback(q, authorName, className, studentId, teacher);
                String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                Map<String, Object> res = new LinkedHashMap<String, Object>();
                res.put("answer", fallback + "\n\n（注：DeepSeek 在线接口调用失败，已自动降级为本地知识库回答。原因：" + reason + "）");
                res.put("mode", "local-fallback");
                res.put("model", model + " (fallback)");
                res.put("authorName", authorName);
                return res;
            }
        }

        Map<String, Object> res = new LinkedHashMap<String, Object>();
        res.put("answer", buildLocalFallback(q, authorName, className, studentId, teacher));
        res.put("mode", "local-fallback");
        res.put("model", "local-knowledge-base");
        res.put("authorName", authorName);
        return res;
    }

    public Map<String, Object> getPublicConfig() {
        Properties config = safeLoadConfig();
        String apiKey = getConfig(config, KEY_API_KEY, "");
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("authorName", getConfig(config, KEY_AUTHOR_NAME, ""));
        data.put("className", getConfig(config, KEY_AUTHOR_CLASS, ""));
        data.put("studentId", getConfig(config, KEY_AUTHOR_STUDENT_ID, ""));
        data.put("teacher", getConfig(config, KEY_AUTHOR_TEACHER, DEFAULT_TEACHER));
        data.put("apiUrl", getConfig(config, KEY_API_URL, DEFAULT_API_URL));
        data.put("model", getConfig(config, KEY_MODEL, DEFAULT_MODEL));
        data.put("hasApiKey", Boolean.valueOf(!apiKey.isEmpty()));
        data.put("apiKeyMasked", maskApiKey(apiKey));
        return data;
    }

    public Map<String, Object> saveConfig(Map<String, Object> body) {
        Properties current = safeLoadConfig();
        Map<String, String> next = new LinkedHashMap<String, String>();
        next.put(KEY_AUTHOR_NAME, getConfig(current, KEY_AUTHOR_NAME, ""));
        next.put(KEY_AUTHOR_CLASS, getConfig(current, KEY_AUTHOR_CLASS, ""));
        next.put(KEY_AUTHOR_STUDENT_ID, getConfig(current, KEY_AUTHOR_STUDENT_ID, ""));
        next.put(KEY_AUTHOR_TEACHER, getConfig(current, KEY_AUTHOR_TEACHER, DEFAULT_TEACHER));
        next.put(KEY_API_URL, getConfig(current, KEY_API_URL, DEFAULT_API_URL));
        next.put(KEY_MODEL, getConfig(current, KEY_MODEL, DEFAULT_MODEL));
        next.put(KEY_API_KEY, getConfig(current, KEY_API_KEY, ""));

        if (body != null) {
            if (body.containsKey("authorName") && body.get("authorName") != null) {
                next.put(KEY_AUTHOR_NAME, String.valueOf(body.get("authorName")).trim());
            }
            if (body.containsKey("className") && body.get("className") != null) {
                next.put(KEY_AUTHOR_CLASS, String.valueOf(body.get("className")).trim());
            }
            if (body.containsKey("studentId") && body.get("studentId") != null) {
                next.put(KEY_AUTHOR_STUDENT_ID, String.valueOf(body.get("studentId")).trim());
            }
            if (body.containsKey("teacher") && body.get("teacher") != null) {
                String teacher = String.valueOf(body.get("teacher")).trim();
                if (!teacher.isEmpty()) {
                    next.put(KEY_AUTHOR_TEACHER, teacher);
                }
            }
            if (body.containsKey("apiUrl") && body.get("apiUrl") != null) {
                String url = String.valueOf(body.get("apiUrl")).trim();
                next.put(KEY_API_URL, url.isEmpty() ? DEFAULT_API_URL : url);
            }
            if (body.containsKey("model") && body.get("model") != null) {
                String model = String.valueOf(body.get("model")).trim();
                next.put(KEY_MODEL, model.isEmpty() ? DEFAULT_MODEL : model);
            }

            boolean clearKey = isTruthy(body.get("clearApiKey"));
            if (clearKey) {
                next.put(KEY_API_KEY, "");
            } else if (body.containsKey("apiKey") && body.get("apiKey") != null) {
                String rawKey = String.valueOf(body.get("apiKey")).trim();
                // 若未填或仍为脱敏掩码（含 ****），保留原 API Key 不覆盖
                if (!rawKey.isEmpty() && !rawKey.contains("****")) {
                    next.put(KEY_API_KEY, rawKey);
                }
            }
        }

        ConfigUtil.saveAppConfig(next);
        return getPublicConfig();
    }

    private String callDeepSeekApi(String apiUrl, String model, String apiKey, String systemPrompt, String question)
            throws Exception {
        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.addProperty("temperature", 0.3);

        JsonArray messages = new JsonArray();
        JsonObject sysMsg = new JsonObject();
        sysMsg.addProperty("role", "system");
        sysMsg.addProperty("content", systemPrompt);
        messages.add(sysMsg);

        JsonObject userMsg = new JsonObject();
        userMsg.addProperty("role", "user");
        userMsg.addProperty("content", question);
        messages.add(userMsg);

        payload.add("messages", messages);

        byte[] requestBytes = JsonUtil.gson().toJson(payload).getBytes(StandardCharsets.UTF_8);

        HttpURLConnection conn = null;
        try {
            URL url = new URL(apiUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setDoInput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);

            OutputStream os = conn.getOutputStream();
            try {
                os.write(requestBytes);
                os.flush();
            } finally {
                os.close();
            }

            int status = conn.getResponseCode();
            InputStream is = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
            String responseText = readStream(is);

            if (status < 200 || status >= 300) {
                throw new RuntimeException("HTTP " + status + (responseText.isEmpty() ? "" : ": " + truncate(responseText, 200)));
            }

            JsonObject root = JsonUtil.gson().fromJson(responseText, JsonObject.class);
            if (root != null && root.has("choices") && root.get("choices").isJsonArray()) {
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices.size() > 0 && choices.get(0).isJsonObject()) {
                    JsonObject first = choices.get(0).getAsJsonObject();
                    if (first.has("message") && first.get("message").isJsonObject()) {
                        JsonObject msg = first.getAsJsonObject("message");
                        JsonElement content = msg.get("content");
                        if (content != null && !content.isJsonNull()) {
                            return content.getAsString();
                        }
                    }
                }
            }
            throw new RuntimeException("响应 JSON 缺少 choices[0].message.content");
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String buildSystemPrompt(String authorName, String className, String studentId, String teacher) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是「通用用户权限系统（RBAC）」的专属智能助手，请用简洁、准确、条理清晰的中文回答用户问题。\n");
        sb.append("【作者与课程信息】\n");
        sb.append("- 作者姓名：").append(authorName).append("\n");
        sb.append("- 班级/专业：").append(className).append("\n");
        sb.append("- 学号：").append(studentId).append("\n");
        sb.append("- 指导教师：").append(teacher).append("\n");
        sb.append("- 所属课程：《软件设计与体系结构》大作业\n");
        sb.append("- 系统名称：通用用户权限系统（RBAC）\n\n");
        sb.append("【全部 11 项核心功能】\n");
        sb.append("1. 用户管理（增删改查、分页搜索、默认密码 123456、编辑留空保原密码、禁止删除 admin 和当前登录自身）\n");
        sb.append("2. 角色管理（增删改查、自动生成编码、创建时支持直接勾选权限）\n");
        sb.append("3. 功能菜单管理（增删改查、树形父子结构、展示已绑定操作）\n");
        sb.append("4. 操作（按钮）管理（增删改查，如查询、新增、修改、删除、打开、新建、打印等）\n");
        sb.append("5. 菜单分配操作（将功能菜单与可用操作按钮建立绑定关系 sys_menu_operation）\n");
        sb.append("6. 角色分配权限（按“菜单-操作”矩阵为角色勾选授权 sys_role_permission）\n");
        sb.append("7. 用户分配角色（为用户绑定一个或多个角色 sys_user_role）\n");
        sb.append("8. 登录认证与会话管理（HttpSession 登录态、未登录拦截返回 401、密码脱敏返回）\n");
        sb.append("9. 按钮级权限校验（前端 guardedAction 与后端 RBAC 双重鉴权，无权统一返回 HTTP 403 与“无此权限”）\n");
        sb.append("10. 业务文档工作台验证（模拟文档打开、查询、新建、修改、删除、打印按钮以直观验证 RBAC 鉴权）\n");
        sb.append("11. DeepSeek 智能问答助手（支持在线 DeepSeek API 与本地知识库自动降级，可在右上角配置作者与 API Key）\n\n");
        sb.append("【技术体系结构】\n");
        sb.append("- 后端：Java 8 + JavaEE Servlet/Filter + 内嵌 Tomcat 9 + SQLite（兼容 MySQL 建表脚本 sql/schema_mysql.sql）\n");
        sb.append("- 架构模式：经典分层 MVC 架构（model 实体层、dao 数据访问层、service 业务逻辑层、filter 拦截器层、controller 控制层、utility 通用工具层）\n");
        sb.append("- 泛型与统一封装：IDAO<T, TID> 泛型数据访问接口、Result<T> 统一响应封装、PageResult<T> 通用分页模型\n");
        sb.append("- 数据模型：RBAC 5 张核心实体/关系扩展共 7 张表（sys_user、sys_role、sys_menu、sys_operation、sys_menu_operation、sys_role_permission、sys_user_role）\n");
        sb.append("- 预置演示账号：admin/123456（超级管理员）、permadmin/123456（权限管理员）、zhangsan/123456（普通用户）。\n");
        sb.append("回答时若涉及作者或功能，务必基于上述真实信息回答，不要编造。");
        return sb.toString();
    }

    private String buildLocalFallback(String question, String authorName, String className, String studentId, String teacher) {
        String q = question.toLowerCase();
        boolean askAuthor = containsAny(q, "作者", "是谁", "谁做", "谁写", "谁开发", "姓名", "名字", "学号", "班级", "老师", "教师");
        boolean askFunc = containsAny(q, "功能", "模块", "能做", "做什么", "作用", "有什么用", "特性", "演示");
        boolean askArch = containsAny(q, "架构", "技术", "mvc", "数据库", "泛型", "分层", "表结构", "sqlite", "mysql", "tomcat", "servlet", "result", "idao");
        boolean askPerm = containsAny(q, "权限", "角色", "怎么用", "使用", "rbac", "登录", "账号", "密码", "无此权限", "403");

        StringBuilder sb = new StringBuilder();
        if (askAuthor && !askFunc && !askArch && !askPerm) {
            sb.append("本系统「通用用户权限系统（RBAC）」的作者与课程信息如下：\n");
            sb.append("• 作者姓名：").append(authorName).append("\n");
            sb.append("• 班级/专业：").append(className).append("\n");
            sb.append("• 学号：").append(studentId).append("\n");
            sb.append("• 指导教师：").append(teacher).append("\n");
            sb.append("• 所属课程：《软件设计与体系结构》大作业\n");
            sb.append("（提示：如需修改作者信息，可在页面右上角“作者与 DeepSeek 配置”或 config/app.properties 中更新，保存后即时生效。）");
            return sb.toString();
        }

        if (askFunc && !askArch && !askPerm) {
            sb.append("本系统由 ").append(authorName).append(" 开发，共包含 11 项核心功能：\n");
            appendFeatureList(sb);
            return sb.toString();
        }

        if (askArch && !askPerm) {
            sb.append("本系统（作者：").append(authorName).append("，指导教师：").append(teacher).append("）采用经典分层 MVC 体系结构：\n");
            sb.append("1. 分层设计：model（实体层）→ dao（数据访问层）→ service（业务逻辑层）→ filter（编码/CORS/会话拦截层）→ controller（Servlet 控制层）→ utility（工具与统一封装层）。\n");
            sb.append("2. 泛型抽象：定义 IDAO<T, TID> 统一 CRUD 契约、Result<T> 统一响应体（success/code/message/value/exception）、PageResult<T> 统一分页体。\n");
            sb.append("3. RBAC 数据库（7 张表）：sys_user、sys_role、sys_menu、sys_operation、sys_menu_operation、sys_role_permission、sys_user_role，默认运行在零部署 SQLite 上并附带 MySQL 建表脚本。\n");
            sb.append("4. Web 容器与通信：Java 8 + Servlet/Filter + 内嵌 Tomcat 9 + Gson JSON + 原生前端页面，前后端通过 RESTful JSON 接口交互。");
            return sb.toString();
        }

        if (askPerm) {
            sb.append("通用用户权限系统（RBAC，作者：").append(authorName).append("）使用与授权流程如下：\n");
            sb.append("1. 登录入口与预置账号：\n");
            sb.append("   • admin / 123456（超级管理员：拥有全部 26 项菜单-操作权限）\n");
            sb.append("   • permadmin / 123456（权限管理员：负责查询用户并分配角色、查询角色并分配权限）\n");
            sb.append("   • zhangsan / 123456（普通用户：仅拥有文档打开/查询及用户列表查询权限）\n");
            sb.append("2. 授权链路：菜单管理（绑定操作）→ 角色管理（勾选菜单-操作权限矩阵）→ 用户管理（分配角色）。\n");
            sb.append("3. 权限校验：前端交互与后端 Servlet 均基于 user → role → menu_operation 链路实时鉴权，无权限时统一返回 HTTP 403 与“无此权限”提示。");
            return sb.toString();
        }

        // 默认综合介绍（覆盖作者、功能列表与技术亮点）
        sb.append("您好！我是「通用用户权限系统（RBAC）」智能助手。\n");
        sb.append("【作者信息】作者：").append(authorName)
          .append(" | 班级：").append(className)
          .append(" | 学号：").append(studentId)
          .append(" | 指导教师：").append(teacher)
          .append("（《软件设计与体系结构》大作业）。\n\n");
        sb.append("【11 项核心功能】\n");
        appendFeatureList(sb);
        sb.append("\n【架构亮点】采用 Java 8 + JavaEE Servlet/Filter + 内嵌 Tomcat 9 + SQLite（兼容 MySQL）的经典 MVC 分层架构，使用 IDAO<T, TID> 与 Result<T> 泛型封装，实现严格前后端双重 RBAC 按钮级鉴权。\n");
        sb.append("【演示账号】admin / 123456（超级管理员）、permadmin / 123456（权限管理员）、zhangsan / 123456（普通用户）。");
        return sb.toString();
    }

    private void appendFeatureList(StringBuilder sb) {
        sb.append("1. 用户管理（增删改查、分页搜索、默认密码、禁删 admin/自身）\n");
        sb.append("2. 角色管理（增删改查、编码自动生成、新建时可直接授权）\n");
        sb.append("3. 功能菜单管理（增删改查、层级结构及已绑定操作展示）\n");
        sb.append("4. 操作（按钮）管理（增删改查）\n");
        sb.append("5. 菜单分配操作（配置 sys_menu_operation）\n");
        sb.append("6. 角色分配权限（矩阵勾选配置 sys_role_permission）\n");
        sb.append("7. 用户分配角色（多角色绑定 sys_user_role）\n");
        sb.append("8. 登录与会话管理（HttpSession 登录态、密码脱敏、401 拦截）\n");
        sb.append("9. 按钮级权限校验（无权拦截并提示 HTTP 403“无此权限”）\n");
        sb.append("10. 业务文档工作台验证（文档打开/查询/新建/修改/删除/打印权限演示）\n");
        sb.append("11. DeepSeek 智能问答（在线 API 与本地知识库自动兜底）\n");
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private Properties safeLoadConfig() {
        Properties cfg = ConfigUtil.loadAppConfig();
        return cfg == null ? new Properties() : cfg;
    }

    private String getConfig(Properties config, String key, String defaultVal) {
        String val = config.getProperty(key);
        return (val == null || val.trim().isEmpty()) ? defaultVal : val.trim();
    }

    private String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return "";
        }
        String k = apiKey.trim();
        if (k.length() <= 8) {
            return "****";
        }
        return k.substring(0, 3) + "****" + k.substring(k.length() - 4);
    }

    private boolean isTruthy(Object val) {
        if (val == null) {
            return false;
        }
        if (val instanceof Boolean) {
            return ((Boolean) val).booleanValue();
        }
        return "true".equalsIgnoreCase(String.valueOf(val).trim());
    }

    private String readStream(InputStream is) throws Exception {
        if (is == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        try {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString().trim();
        } finally {
            reader.close();
        }
    }

    private String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) {
            return s == null ? "" : s;
        }
        return s.substring(0, maxLen) + "...";
    }
}
