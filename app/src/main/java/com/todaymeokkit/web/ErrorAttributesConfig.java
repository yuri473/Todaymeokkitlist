package com.todaymeokkit.web;

import com.todaymeokkit.config.RequestIdFilter;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.servlet.error.DefaultErrorAttributes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.WebRequest;

/** 오류 화면에 로그와 같은 requestId를 보여 준다 (명세 §2: 오류 ID로 로그 확인). 예외 내용은 노출하지 않는다. */
@Configuration
public class ErrorAttributesConfig {
    @Bean
    public DefaultErrorAttributes errorAttributes() {
        return new DefaultErrorAttributes() {
            @Override
            public Map<String, Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
                Map<String, Object> attrs = super.getErrorAttributes(request, ErrorAttributeOptions.defaults());
                Object attr = request.getAttribute(RequestIdFilter.ATTR, WebRequest.SCOPE_REQUEST);
                String id = attr != null ? attr.toString() : MDC.get(RequestIdFilter.MDC_KEY);
                if (id != null) attrs.put("requestId", id);
                return attrs;
            }
        };
    }
}
