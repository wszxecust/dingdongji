package com.ecust.rights.controller;

import com.ecust.rights.model.Menu;
import com.ecust.rights.service.MenuService;
import com.ecust.rights.service.PermissionService;
import com.ecust.rights.utility.JsonUtil;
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
 * 功能菜单管理接口（严格服务端 RBAC 校验）
 * 映射：/api/menus/*
 */
public class MenuServlet extends HttpServlet {

    private static final String MENU_CODE = "menu_mgr";

    private final MenuService menuService = new MenuService();
    private final PermissionService permissionService = new PermissionService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int currentUserId = getCurrentUserId(req);
        if (currentUserId <= 0) {
            writeFail(resp, 401, "请先登录");
            return;
        }

        String sub = getSubPath(req, "/api/menus");
        if ("".equals(sub) || "/".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "query")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            String keyword = req.getParameter("keyword");
            Result<List<Menu>> res = menuService.findAllWithOperations(keyword);
            writeResult(resp, res);
            return;
        }

        if ("/operations".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "assign_op")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            int menuId = JsonUtil.toInt(req.getParameter("menuId"), 0);
            Result<Map<String, Object>> res = menuService.getMenuOperationView(menuId);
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

        String sub = getSubPath(req, "/api/menus");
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
            Menu menu = parseMenu(body, false);
            Result<Menu> res = menuService.addMenu(menu);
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
            Menu menu = parseMenu(body, true);
            Result<Boolean> res = menuService.updateMenu(menu);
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
            Result<Boolean> res = menuService.deleteMenu(id);
            writeResult(resp, res);
            return;
        }

        if ("/assignOperations".equals(sub)) {
            if (!permissionService.checkPermission(currentUserId, MENU_CODE, "assign_op")) {
                writeFail(resp, 403, "无此权限");
                return;
            }
            Map<String, Object> body = safeReadMap(req);
            if (body == null) {
                writeFail(resp, 400, "请求体 JSON 格式错误");
                return;
            }
            int menuId = JsonUtil.toInt(body.get("menuId"), 0);
            List<Integer> opIds = JsonUtil.toIntList(body.get("operationIds"));
            Result<Boolean> res = menuService.assignOperations(menuId, opIds);
            writeResult(resp, res);
            return;
        }

        writeFail(resp, 400, "不支持的请求操作：" + sub);
    }

    private Menu parseMenu(Map<String, Object> body, boolean includeId) {
        Menu menu = new Menu();
        if (includeId) {
            int id = JsonUtil.toInt(body.get("id"), 0);
            if (id > 0) {
                menu.setId(id);
            }
        }
        menu.setName(getString(body, "name"));
        menu.setCode(getString(body, "code"));
        Object parentIdObj = body.get("parentId");
        if (parentIdObj != null && !String.valueOf(parentIdObj).trim().isEmpty()) {
            menu.setParentId(JsonUtil.toInt(parentIdObj, 0));
        }
        Object sortOrderObj = body.get("sortOrder");
        if (sortOrderObj != null && !String.valueOf(sortOrderObj).trim().isEmpty()) {
            menu.setSortOrder(JsonUtil.toInt(sortOrderObj, 0));
        }
        if (body.containsKey("path")) {
            menu.setPath(getString(body, "path"));
        }
        if (body.containsKey("icon")) {
            menu.setIcon(getString(body, "icon"));
        }
        if (body.containsKey("remark")) {
            menu.setRemark(getString(body, "remark"));
        }
        return menu;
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
