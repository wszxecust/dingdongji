package com.ecust.rights.controller;

import com.ecust.rights.model.User;
import com.ecust.rights.service.PermissionService;
import com.ecust.rights.service.UserService;
import com.ecust.rights.utility.JsonUtil;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 用户管理接口（严格服务端 RBAC 校验）
 * 映射：/api/users/*
 */
public class UserServlet extends HttpServlet {

    private static final String MENU_CODE = "user_mgr";

    private final UserService userService = new UserService();
    private final PermissionService permissionService = new PermissionService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int currentUserId = getCurrentUserId(req);
        if (currentUserId <= 0) {
            writeFail(resp, 401, "请先登录");
            return;
        }

        String sub = getSubPath(req, "/api/users");
        if ("".equals(sub) || "/".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "query")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            String keyword = req.getParameter("keyword");
            int pageNum = JsonUtil.toInt(req.getParameter("pageNum"), 1);
            int pageSize = JsonUtil.toInt(req.getParameter("pageSize"), 10);
            Result<PageResult<User>> res = userService.findByPage(keyword, pageNum, pageSize);
            writeResult(resp, res);
            return;
        }

        if ("/roles".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "assign_role")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            int userId = JsonUtil.toInt(req.getParameter("userId"), 0);
            Result<Map<String, Object>> res = userService.getUserRoleView(userId);
            writeResult(resp, res);
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int currentUserId = getCurrentUserId(req);
        if (currentUserId <= 0) {
            writeFail(resp, 401, "请先登录");
            return;
        }

        String sub = getSubPath(req, "/api/users");
        if ("/add".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "add")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            User user = parseUser(body, false);
            List<Integer> roleIds = body.containsKey("roleIds") ? JsonUtil.toIntList(body.get("roleIds")) : null;
            Result<User> res = userService.addUser(user, roleIds);
            writeResult(resp, res);
            return;
        }

        if ("/update".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "edit")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            User user = parseUser(body, true);
            boolean hasRoleIds = body.containsKey("roleIds");
            List<Integer> roleIds = hasRoleIds ? JsonUtil.toIntList(body.get("roleIds")) : null;
            Result<Boolean> res = userService.updateUser(user, roleIds, hasRoleIds);
            writeResult(resp, res);
            return;
        }

        if ("/delete".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "delete")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            int id = JsonUtil.toInt(body.get("id"), 0);
            Result<Boolean> res = userService.deleteUser(id, currentUserId);
            writeResult(resp, res);
            return;
        }

        if ("/assignRoles".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "assign_role")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            int userId = JsonUtil.toInt(body.get("userId"), 0);
            List<Integer> roleIds = JsonUtil.toIntList(body.get("roleIds"));
            Result<Boolean> res = userService.assignRoles(userId, roleIds);
            writeResult(resp, res);
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    private User parseUser(Map<String, Object> body, boolean includeId) {
        User user = new User();
        if (includeId) {
            int id = JsonUtil.toInt(body.get("id"), 0);
            if (id > 0) {
                user.setId(id);
            }
        }
        user.setUsername(getString(body, "username"));
        user.setPassword(getString(body, "password"));
        if (body.containsKey("email")) {
            user.setEmail(getString(body, "email"));
        }
        if (body.containsKey("phone")) {
            user.setPhone(getString(body, "phone"));
        }
        if (body.containsKey("remark")) {
            user.setRemark(getString(body, "remark"));
        }
        Object statusObj = body.get("status");
        if (statusObj != null && !String.valueOf(statusObj).trim().isEmpty()) {
            user.setStatus(JsonUtil.toInt(statusObj, 1));
        }
        return user;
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
        return val == null ? null : String.valueOf(val);
    }

    private String getSubPath(HttpServletRequest req, String prefix) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) {
            return "";
        }
        String path = (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) ? uri.substring(ctx.length()) : uri;
        if (path.startsWith(prefix)) {
            return path.substring(prefix.length());
        }
        return path;
    }

    private void writeFail(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        JsonUtil.writeJson(resp, Result.fail(status, message));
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
