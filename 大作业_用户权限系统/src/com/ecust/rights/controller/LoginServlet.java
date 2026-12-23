package com.ecust.rights.controller;

import com.ecust.rights.model.User;
import com.ecust.rights.service.LoginService;
import com.ecust.rights.utility.JsonUtil;
import com.ecust.rights.utility.Result;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;

/**
 * 登录、退出、当前会话与健康检查接口
 * 映射：/api/login, /api/logout, /api/me, /api/health
 */
public class LoginServlet extends HttpServlet {

    private final LoginService loginService = new LoginService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = getRequestPath(req);
        if ("/api/health".equals(path)) {
            resp.setStatus(HttpServletResponse.SC_OK);
            JsonUtil.writeJson(resp, Result.ok("OK", "服务运行正常"));
            return;
        }
        if ("/api/me".equals(path)) {
            int userId = getCurrentUserId(req);
            if (userId <= 0) {
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                JsonUtil.writeJson(resp, Result.fail(401, "请先登录"));
                return;
            }
            Result<Map<String, Object>> result = loginService.getCurrentUserProfile(userId);
            writeResult(resp, result);
            return;
        }
        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        JsonUtil.writeJson(resp, Result.fail(400, "不支持的请求路径：" + path));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = getRequestPath(req);
        if ("/api/login".equals(path)) {
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                JsonUtil.writeJson(resp, Result.fail(400, "请求体 JSON 格式错误"));
                return;
            }
            String username = getString(body, "username");
            String password = getString(body, "password");

            Result<Map<String, Object>> result = loginService.login(username, password);
            if (result.isSuccess() && result.getValue() != null) {
                Object userObj = result.getValue().get("user");
                if (userObj instanceof User) {
                    User user = (User) userObj;
                    HttpSession session = req.getSession(true);
                    session.setAttribute("currentUserId", user.getId());
                    session.setAttribute("currentUsername", user.getUsername());
                    session.setMaxInactiveInterval(60 * 60 * 4);
                }
            }
            writeResult(resp, result);
            return;
        }
        if ("/api/logout".equals(path)) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            resp.setStatus(HttpServletResponse.SC_OK);
            JsonUtil.writeJson(resp, Result.ok(Boolean.TRUE, "已退出登录"));
            return;
        }
        resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        JsonUtil.writeJson(resp, Result.fail(400, "不支持的请求路径：" + path));
    }

    private int getCurrentUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) {
            return 0;
        }
        Object uid = session.getAttribute("currentUserId");
        return (uid instanceof Integer) ? ((Integer) uid).intValue() : 0;
    }

    private Map<String, Object> safeReadMap(HttpServletRequest req) {
        try {
            return JsonUtil.readJsonMap(req);
        } catch (Exception e) {
            return null;
        }
    }

    private String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? "" : String.valueOf(val);
    }

    private String getRequestPath(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) {
            return "";
        }
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    private void writeResult(HttpServletResponse resp, Result<?> result) throws IOException {
        if (result.isSuccess()) {
            resp.setStatus(HttpServletResponse.SC_OK);
        } else {
            int code = result.getCode();
            resp.setStatus((code >= 400 && code < 600) ? code : HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
        JsonUtil.writeJson(resp, result);
    }
}
