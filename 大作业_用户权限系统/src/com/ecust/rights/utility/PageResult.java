package com.ecust.rights.utility;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用分页结果封装类。
 */
public class PageResult<T> {
    public List<T> list;
    public int total;
    public int pageNum;
    public int pageSize;

    public PageResult() {
        this.list = new ArrayList<T>();
    }

    public PageResult(List<T> list, int total, int pageNum, int pageSize) {
        this.list = list != null ? list : new ArrayList<T>();
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
