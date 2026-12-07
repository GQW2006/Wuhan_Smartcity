package com.wuhan.smartcity.common;

/** 资源不存在，对应 Python 后端 fail(msg='id not found', http=404) */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
