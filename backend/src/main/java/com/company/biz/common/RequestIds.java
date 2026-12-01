package com.company.biz.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class RequestIds {

    private RequestIds() {
    }

    public static String current() {
        Object request = RequestContextHolder.getRequestAttributes();
        if (request instanceof ServletRequestAttributes attributes) {
            HttpServletRequest servletRequest = attributes.getRequest();
            Object requestId = servletRequest.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE);
            if (requestId != null) {
                return requestId.toString();
            }
        }
        return null;
    }
}
