package com.ecust.rights.service;

import com.ecust.rights.dao.RoleDAO;
import com.ecust.rights.dao.UserDAO;
import com.ecust.rights.dao.UserRoleDAO;
import com.ecust.rights.model.Role;
import com.ecust.rights.model.User;
import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户管理业务服务
 */
public class UserService {

    private final UserDAO userDAO = new UserDAO();
    private final RoleDAO roleDAO = new RoleDAO();
    private final UserRoleDAO userRoleDAO = new UserRoleDAO();

    public Result<PageResult<User>> findByPage(String keyword, int pageNum, int pageSize) {
        int safePageNum = pageNum <= 0 ? 1 : pageNum;
        int safePageSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        Result<PageResult<User>> result = userDAO.findByPage(keyword == null ? "" : keyword.trim(), safePageNum, safePageSize);
        if (result.isSuccess() && result.getValue() != null && result.getValue().getList() != null) {
            for (User u : result.getValue().getList()) {
                if (u != null) {
                    u.setPassword("");
                }
            }
        }
        return result;
    }

    public Result<User> addUser(User user, List<Integer> roleIds) {
        if (user == null) {
            return Result.fail(400, "用户信息不能为空");
        }
        String username = trimToEmpty(user.getUsername());
        if (username.isEmpty()) {
            return Result.fail(400, "用户名不能为空");
        }
        user.setUsername(username);

        Result<User> existsRes = userDAO.findByUsername(username);
        if (!existsRes.isSuccess()) {
            return Result.fail(existsRes.getCode() >= 400 ? existsRes.getCode() : 500, existsRes.getMessage());
        }
        if (existsRes.getValue() != null) {
            return Result.fail(400, "用户名已存在：" + username);
        }

        String password = trimToEmpty(user.getPassword());
        if (password.isEmpty()) {
            user.setPassword("123456");
        } else {
            user.setPassword(password);
        }

        if (user.getStatus() == null) {
            user.setStatus(1);
        }
        user.setEmail(trimToEmpty(user.getEmail()));
        user.setPhone(trimToEmpty(user.getPhone()));
        user.setRemark(trimToEmpty(user.getRemark()));

        Result<User> saveRes = userDAO.save(user);
        if (!saveRes.isSuccess() || saveRes.getValue() == null) {
            return saveRes;
        }

        User saved = saveRes.getValue();
        Integer savedId = saved.getId();
        if (savedId != null && savedId.intValue() > 0 && roleIds != null && !roleIds.isEmpty()) {
            Result<Boolean> assignRes = userRoleDAO.replaceUserRoles(savedId.intValue(), roleIds);
            if (!assignRes.isSuccess()) {
                saved.setPassword("");
                return Result.fail(assignRes.getCode() >= 400 ? assignRes.getCode() : 500,
                        "用户已创建，但分配角色失败：" + assignRes.getMessage(), saved);
            }
            saved.setRoleIds(roleIds);
        }

        saved.setPassword("");
        return Result.ok(saved, "新增用户成功");
    }

    public Result<Boolean> updateUser(User user, List<Integer> roleIds, boolean updateRoles) {
        if (user == null || user.getId() == null || user.getId().intValue() <= 0) {
            return Result.fail(400, "用户 ID 无效");
        }
        int userId = user.getId().intValue();

        Result<User> existingRes = userDAO.findById(userId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        User existing = existingRes.getValue();
        if (existing == null) {
            return Result.fail(400, "用户不存在");
        }

        String username = trimToEmpty(user.getUsername());
        if (username.isEmpty()) {
            return Result.fail(400, "用户名不能为空");
        }
        user.setUsername(username);

        if (!username.equals(existing.getUsername())) {
            Result<User> dupRes = userDAO.findByUsername(username);
            if (!dupRes.isSuccess()) {
                return Result.fail(dupRes.getCode() >= 400 ? dupRes.getCode() : 500, dupRes.getMessage());
            }
            if (dupRes.getValue() != null && dupRes.getValue().getId() != null
                    && dupRes.getValue().getId().intValue() != userId) {
                return Result.fail(400, "用户名已存在：" + username);
            }
        }

        // 若未传入新密码，保留原密码不覆盖
        String newPwd = trimToEmpty(user.getPassword());
        if (newPwd.isEmpty()) {
            user.setPassword(existing.getPassword());
        } else {
            user.setPassword(newPwd);
        }

        if (user.getStatus() == null) {
            user.setStatus(existing.getStatus() == null ? 1 : existing.getStatus().intValue());
        }
        user.setEmail(user.getEmail() == null ? existing.getEmail() : trimToEmpty(user.getEmail()));
        user.setPhone(user.getPhone() == null ? existing.getPhone() : trimToEmpty(user.getPhone()));
        user.setRemark(user.getRemark() == null ? existing.getRemark() : trimToEmpty(user.getRemark()));

        Result<Boolean> updateRes = userDAO.update(user);
        if (!updateRes.isSuccess()) {
            return updateRes;
        }

        if (updateRoles) {
            List<Integer> safeRoleIds = roleIds == null ? Collections.<Integer>emptyList() : roleIds;
            Result<Boolean> roleRes = userRoleDAO.replaceUserRoles(userId, safeRoleIds);
            if (!roleRes.isSuccess()) {
                return roleRes;
            }
        }

        return Result.ok(Boolean.TRUE, "修改用户成功");
    }

    public Result<Boolean> deleteUser(int userId, int currentUserId) {
        if (userId <= 0) {
            return Result.fail(400, "用户 ID 无效");
        }
        if (userId == currentUserId) {
            return Result.fail(400, "不能删除当前正在登录的账号");
        }

        Result<User> existingRes = userDAO.findById(userId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        User existing = existingRes.getValue();
        if (existing == null) {
            return Result.fail(400, "用户不存在");
        }
        if ("admin".equalsIgnoreCase(existing.getUsername())) {
            return Result.fail(400, "禁止删除系统内置 admin 账号");
        }

        return userDAO.deleteById(userId);
    }

    public Result<Map<String, Object>> getUserRoleView(int userId) {
        if (userId <= 0) {
            return Result.fail(400, "用户 ID 无效");
        }
        Result<User> existingRes = userDAO.findById(userId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "用户不存在");
        }

        Result<List<Role>> allRolesRes = roleDAO.findAll();
        if (!allRolesRes.isSuccess()) {
            return Result.fail(allRolesRes.getCode() >= 400 ? allRolesRes.getCode() : 500, allRolesRes.getMessage());
        }
        Result<List<Integer>> userRoleIdsRes = userRoleDAO.findRoleIdsByUserId(userId);
        if (!userRoleIdsRes.isSuccess()) {
            return Result.fail(userRoleIdsRes.getCode() >= 400 ? userRoleIdsRes.getCode() : 500, userRoleIdsRes.getMessage());
        }

        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("allRoles", allRolesRes.getValue() == null ? Collections.emptyList() : allRolesRes.getValue());
        data.put("userRoleIds", userRoleIdsRes.getValue() == null ? Collections.emptyList() : userRoleIdsRes.getValue());
        return Result.ok(data, "获取用户角色成功");
    }

    public Result<Boolean> assignRoles(int userId, List<Integer> roleIds) {
        if (userId <= 0) {
            return Result.fail(400, "用户 ID 无效");
        }
        Result<User> existingRes = userDAO.findById(userId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "用户不存在");
        }

        List<Integer> safeRoleIds = roleIds == null ? Collections.<Integer>emptyList() : roleIds;
        Result<Boolean> res = userRoleDAO.replaceUserRoles(userId, safeRoleIds);
        if (res.isSuccess()) {
            return Result.ok(Boolean.TRUE, "分配角色成功");
        }
        return res;
    }

    private String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
