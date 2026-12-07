package com.wuhan.smartcity.common;

/** 请求参数不合法，对应 Python 后端 fail(..., http=400) */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
