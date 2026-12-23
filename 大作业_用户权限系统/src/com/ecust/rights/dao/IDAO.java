package com.ecust.rights.dao;

import com.ecust.rights.utility.PageResult;
import com.ecust.rights.utility.Result;

import java.util.List;

/**
 * 通用 DAO 接口定义。
 */
public interface IDAO<T, TID> {
    Result<T> save(T entity);

    Result<Boolean> update(T entity);

    Result<Boolean> deleteById(TID id);

    Result<T> findById(TID id);

    Result<List<T>> findAll();

    Result<PageResult<T>> findByPage(String keyword, int pageNum, int pageSize);
}
