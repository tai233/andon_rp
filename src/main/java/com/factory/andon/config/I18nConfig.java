package com.factory.andon.config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Enumeration;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;

@Configuration
public class I18nConfig {
    public static final Locale VI = Locale.forLanguageTag("vi");
    public static final Locale EN = Locale.ENGLISH;
    public static final Locale ZH = Locale.SIMPLIFIED_CHINESE;
    private static final String COOKIE = "lang";

    public static Locale parse(String code) {
        if (code == null) return null;
        return switch (code.toLowerCase(Locale.ROOT)) {
            case "vi" -> VI;
            case "en" -> EN;
            case "zh" -> ZH;
            default -> null;
        };
    }

    @Bean
    LocaleResolver localeResolver() {
        return new LocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest req) {
                Cookie[] cookies = req.getCookies();
                if (cookies != null) {
                    for (Cookie c : cookies) {
                        if (COOKIE.equals(c.getName())) {
                            Locale l = parse(c.getValue());
                            if (l != null) return l;
                        }
                    }
                }
                if (req.getHeader("Accept-Language") == null) return VI;
                for (Enumeration<Locale> e = req.getLocales(); e.hasMoreElements(); ) {
                    Locale l = parse(e.nextElement().getLanguage());
                    if (l != null) return l;
                }
                return VI;
            }

            @Override
            public void setLocale(HttpServletRequest req, HttpServletResponse res, Locale locale) {
                Cookie c = new Cookie(COOKIE, locale == null ? "" : locale.getLanguage());
                c.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
                c.setHttpOnly(true);
                c.setMaxAge(locale == null ? 0 : 365 * 24 * 3600);
                res.addCookie(c);
            }
        };
    }

    @Bean
    LocalValidatorFactoryBean validator(MessageSource messageSource) {
        LocalValidatorFactoryBean v = new LocalValidatorFactoryBean();
        v.setValidationMessageSource(messageSource);
        return v;
    }
}
