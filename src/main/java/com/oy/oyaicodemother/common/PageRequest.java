package com.oy.oyaicodemother.common;

import lombok.Data;
//对于分页的请求，统一使用这个类接收前端的参数，后续分类的业务就不用新建一个类了
@Data
public class PageRequest {

    //页号
    private int pageNum = 1;

    //页面大小
    private int pageSize = 10;

    //排序字段
    private String sortField;

    //排序顺序，默认降序
    private String sortOrder = "descend";
}
