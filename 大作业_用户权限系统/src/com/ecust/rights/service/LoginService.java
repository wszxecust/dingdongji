package com.ecust.rights.service;

import com.ecust.rights.dao.RolePermissionDAO;
import com.ecust.rights.dao.UserDAO;
import com.ecust.rights.dao.UserRoleDAO;
import com.ecust.rights.model.Role;
import com.ecust.rights.model.User;
import com.ecust.rights.utility.Result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录与当前会话用户信息服务
 */
public class LoginService {

    private final UserDAO userDAO = new UserDAO();
    private final UserRoleDAO userRoleDAO = new UserRoleDAO();
    private final RolePermissionDAO rolePermissionDAO = new RolePermissionDAO();

    public Result<Map<String, Object>> login(String username, String password) {
        String safeUsername = username == null ? "" : username.trim();
        String safePassword = password == null ? "" : password;
        if (safeUsername.isEmpty() || safePassword.isEmpty()) {
            return Result.fail(400, "请输入用户名和密码");
        }

        Result<User> userRes = userDAO.findByUsernameAndPassword(safeUsername, safePassword);
        if (!userRes.isSuccess()) {
            return Result.fail(userRes.getCode() >= 400 ? userRes.getCode() : 500, userRes.getMessage());
        }

        User user = userRes.getValue();
        if (user == null) {
            return Result.fail(400, "用户名或密码错误");
        }

        Integer status = user.getStatus();
        if (status != null && status.intValue() == 0) {
            return Result.fail(400, "该账号已被禁用，请联系管理员");
        }

        return Result.ok(buildUserProfile(user), "登录成功");
    }

    public Result<Map<String, Object>> getCurrentUserProfile(int userId) {
        if (userId <= 0) {
            return Result.fail(401, "请先登录");
        }

        Result<User> userRes = userDAO.findById(userId);
        if (!userRes.isSuccess()) {
            return Result.fail(userRes.getCode() >= 400 ? userRes.getCode() : 500, userRes.getMessage());
        }

        User user = userRes.getValue();
        if (user == null) {
            return Result.fail(401, "登录状态已失效，请重新登录");
        }

        Integer status = user.getStatus();
        if (status != null && status.intValue() == 0) {
            return Result.fail(403, "账号已被禁用，请联系管理员");
        }

        return Result.ok(buildUserProfile(user), "获取当前用户信息成功");
    }

    public Map<String, Object> buildUserProfile(User user) {
        user.setPassword("");

        Integer uid = user.getId();
        int userId = uid == null ? 0 : uid.intValue();

        List<Role> roles = Collections.emptyList();
        List<String> permissions = Collections.emptyList();

        if (userId > 0) {
            Result<List<Role>> rolesRes = userRoleDAO.findRolesByUserId(userId);
            if (rolesRes.isSuccess() && rolesRes.getValue() != null) {
                roles = rolesRes.getValue();
            }

            Result<List<String>> permRes = rolePermissionDAO.findUserPermissionKeys(userId);
            if (permRes.isSuccess() && permRes.getValue() != null) {
                permissions = permRes.getValue();
            }
        }

        Map<String, Object> profile = new LinkedHashMap<String, Object>();
        profile.put("user", user);
        profile.put("roles", roles);
        profile.put("permissions", permissions);
        return profile;
    }
}
