package com.factory.andon.web;

import com.factory.andon.config.I18nConfig;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.LocaleResolver;

@Controller
public class LangController {
    private final LocaleResolver resolver;

    public LangController(LocaleResolver resolver) { this.resolver = resolver; }

    @GetMapping("/lang")
    public void change(@RequestParam("l") String code,
                       @RequestParam(value = "next", required = false) String next,
                       HttpServletRequest req, HttpServletResponse res) throws IOException {
        Locale loc = I18nConfig.parse(code);
        if (loc != null) resolver.setLocale(req, res, loc);
        res.sendRedirect(req.getContextPath() + safe(next));
    }

    static String safe(String next) {
        if (next == null || next.length() < 1 || next.charAt(0) != '/') return "/";
        if (next.length() > 1 && (next.charAt(1) == '/' || next.charAt(1) == '\\')) return "/";
        for (int i = 0; i < next.length(); i++) {
            if (next.charAt(i) < 0x20) return "/";
        }
        return next;
    }
}
