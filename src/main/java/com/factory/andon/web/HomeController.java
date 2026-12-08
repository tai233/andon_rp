package com.factory.andon.web;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
    private final MessageSource ms;

    public HomeController(MessageSource ms) { this.ms = ms; }

    @GetMapping("/login")
    public String login() { return "login"; }

    @GetMapping("/")
    public String home(Authentication auth, Model model, Locale locale) {
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_VIEWER"))) {
            return "redirect:/admin";
        }
        model.addAttribute("title", ms.getMessage("msg.home.title", null, locale));
        model.addAttribute("text", ms.getMessage("msg.home.text", null, locale));
        model.addAttribute("type", "info");
        return "message";
    }
}
