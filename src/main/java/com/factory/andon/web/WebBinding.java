package com.factory.andon.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class WebBinding {
    @InitBinder
    public void init(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ModelAttribute("currentUrl")
    public String currentUrl(HttpServletRequest req) {
        if (!"GET".equals(req.getMethod())) return "/";
        String uri = req.getRequestURI().substring(req.getContextPath().length());
        String qs = req.getQueryString();
        return qs == null ? uri : uri + "?" + qs;
    }
}
