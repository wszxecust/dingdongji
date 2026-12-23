package com.ecust.rights.service;

import com.ecust.rights.dao.MenuDAO;
import com.ecust.rights.dao.MenuOperationDAO;
import com.ecust.rights.dao.OperationDAO;
import com.ecust.rights.model.Menu;
import com.ecust.rights.model.Operation;
import com.ecust.rights.utility.Result;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 功能菜单管理业务服务
 */
public class MenuService {

    private final MenuDAO menuDAO = new MenuDAO();
    private final OperationDAO operationDAO = new OperationDAO();
    private final MenuOperationDAO menuOperationDAO = new MenuOperationDAO();

    public Result<List<Menu>> findAllWithOperations(String keyword) {
        return menuDAO.findAllWithOperations(keyword == null ? "" : keyword.trim());
    }

    public Result<Menu> addMenu(Menu menu) {
        if (menu == null) {
            return Result.fail(400, "菜单信息不能为空");
        }
        String name = trimToEmpty(menu.getName());
        String code = trimToEmpty(menu.getCode());
        if (name.isEmpty()) {
            return Result.fail(400, "菜单名称不能为空");
        }
        if (code.isEmpty()) {
            return Result.fail(400, "菜单编码不能为空");
        }
        menu.setName(name);
        menu.setCode(code);
        if (menu.getParentId() == null) {
            menu.setParentId(0);
        }
        if (menu.getSortOrder() == null) {
            menu.setSortOrder(0);
        }
        menu.setPath(trimToEmpty(menu.getPath()));
        menu.setIcon(trimToEmpty(menu.getIcon()));
        menu.setRemark(trimToEmpty(menu.getRemark()));

        Result<Menu> byCode = menuDAO.findByCode(code);
        if (!byCode.isSuccess()) {
            return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
        }
        if (byCode.getValue() != null) {
            return Result.fail(400, "菜单编码已存在：" + code);
        }

        Result<Menu> saveRes = menuDAO.save(menu);
        if (saveRes.isSuccess() && saveRes.getValue() != null) {
            return Result.ok(saveRes.getValue(), "新增菜单成功");
        }
        return saveRes;
    }

    public Result<Boolean> updateMenu(Menu menu) {
        if (menu == null || menu.getId() == null || menu.getId().intValue() <= 0) {
            return Result.fail(400, "菜单 ID 无效");
        }
        int menuId = menu.getId().intValue();

        Result<Menu> existingRes = menuDAO.findById(menuId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        Menu existing = existingRes.getValue();
        if (existing == null) {
            return Result.fail(400, "菜单不存在");
        }

        String name = trimToEmpty(menu.getName());
        String code = trimToEmpty(menu.getCode());
        if (name.isEmpty()) {
            return Result.fail(400, "菜单名称不能为空");
        }
        if (code.isEmpty()) {
            code = trimToEmpty(existing.getCode());
        }
        menu.setName(name);
        menu.setCode(code);

        if (menu.getParentId() == null) {
            menu.setParentId(existing.getParentId() == null ? 0 : existing.getParentId().intValue());
        }
        if (menu.getSortOrder() == null) {
            menu.setSortOrder(existing.getSortOrder() == null ? 0 : existing.getSortOrder().intValue());
        }
        menu.setPath(menu.getPath() == null ? existing.getPath() : trimToEmpty(menu.getPath()));
        menu.setIcon(menu.getIcon() == null ? existing.getIcon() : trimToEmpty(menu.getIcon()));
        menu.setRemark(menu.getRemark() == null ? existing.getRemark() : trimToEmpty(menu.getRemark()));

        if (!code.equals(existing.getCode())) {
            Result<Menu> byCode = menuDAO.findByCode(code);
            if (!byCode.isSuccess()) {
                return Result.fail(byCode.getCode() >= 400 ? byCode.getCode() : 500, byCode.getMessage());
            }
            if (byCode.getValue() != null && byCode.getValue().getId() != null
                    && byCode.getValue().getId().intValue() != menuId) {
                return Result.fail(400, "菜单编码已存在：" + code);
            }
        }

        Result<Boolean> updateRes = menuDAO.update(menu);
        if (updateRes.isSuccess()) {
            return Result.ok(Boolean.TRUE, "修改菜单成功");
        }
        return updateRes;
    }

    public Result<Boolean> deleteMenu(int menuId) {
        if (menuId <= 0) {
            return Result.fail(400, "菜单 ID 无效");
        }
        Result<Menu> existingRes = menuDAO.findById(menuId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "菜单不存在");
        }
        return menuDAO.deleteById(menuId);
    }

    public Result<Map<String, Object>> getMenuOperationView(int menuId) {
        if (menuId <= 0) {
            return Result.fail(400, "菜单 ID 无效");
        }
        Result<Menu> existingRes = menuDAO.findById(menuId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "菜单不存在");
        }

        Result<List<Operation>> allOpsRes = operationDAO.findAll();
        if (!allOpsRes.isSuccess()) {
            return Result.fail(allOpsRes.getCode() >= 400 ? allOpsRes.getCode() : 500, allOpsRes.getMessage());
        }
        Result<List<Integer>> assignedRes = menuOperationDAO.findOperationIdsByMenuId(menuId);
        if (!assignedRes.isSuccess()) {
            return Result.fail(assignedRes.getCode() >= 400 ? assignedRes.getCode() : 500, assignedRes.getMessage());
        }

        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("allOperations", allOpsRes.getValue() == null ? Collections.emptyList() : allOpsRes.getValue());
        data.put("assignedOperationIds", assignedRes.getValue() == null ? Collections.emptyList() : assignedRes.getValue());
        return Result.ok(data, "获取菜单操作成功");
    }

    public Result<Boolean> assignOperations(int menuId, List<Integer> operationIds) {
        if (menuId <= 0) {
            return Result.fail(400, "菜单 ID 无效");
        }
        Result<Menu> existingRes = menuDAO.findById(menuId);
        if (!existingRes.isSuccess()) {
            return Result.fail(existingRes.getCode() >= 400 ? existingRes.getCode() : 500, existingRes.getMessage());
        }
        if (existingRes.getValue() == null) {
            return Result.fail(400, "菜单不存在");
        }

        List<Integer> safeIds = operationIds == null ? Collections.<Integer>emptyList() : operationIds;
        Result<Boolean> res = menuOperationDAO.replaceMenuOperations(menuId, safeIds);
        if (res.isSuccess()) {
            return Result.ok(Boolean.TRUE, "分配操作成功");
        }
        return res;
    }

    private String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
