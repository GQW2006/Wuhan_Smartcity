package com.wuhan.smartcity.common;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * 统一响应信封，与 Python 后端 utils/respones.py 保持一致：
 * {"code": 0, "msg": "success", "data": ...}
 */
@JsonPropertyOrder({"code", "msg", "data"})
public class ApiResponse {

    private int code;
    private String msg;
    private Object data;

    public ApiResponse() {
    }

    public ApiResponse(int code, String msg, Object data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static ApiResponse ok(Object data) {
        return new ApiResponse(0, "success", data);
    }

    public static ApiResponse fail(String msg) {
        return new ApiResponse(20001, msg, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
