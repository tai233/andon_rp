package com.factory.andon.web;

import com.factory.andon.model.AppUser;
import com.factory.andon.repo.RepairRecordRepository;
import com.factory.andon.repo.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.context.MessageSource;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/users")
public class UserAdminController {
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final Set<String> ROLES = Set.of("USER", "VIEWER");
    private static final int PW_MIN = 8, PW_MAX = 64;

    private final UserRepository users;
    private final RepairRecordRepository records;
    private final PasswordEncoder encoder;
    private final SessionRegistry sessions;
    private final MessageSource ms;

    public UserAdminController(UserRepository users, RepairRecordRepository records, PasswordEncoder encoder,
                               SessionRegistry sessions, MessageSource ms) {
        this.users = users;
        this.records = records;
        this.encoder = encoder;
        this.sessions = sessions;
        this.ms = ms;
    }

    @GetMapping
    public String list(Model model) {
        List<AppUser> all = users.findAllByOrderByRoleAscUsernameAsc();
        model.addAttribute("users", all);
        return "users";
    }

    @PostMapping
    public String add(@RequestParam(required = false) String username,
                      @RequestParam(required = false) String role,
                      HttpServletRequest req, RedirectAttributes ra, Locale locale) {
        String pw = req.getParameter("password"), pw2 = req.getParameter("password2");
        String err = checkName(username, null);
        if (err == null && (role == null || !ROLES.contains(role))) err = "users.err.role";
        if (err == null) err = checkPassword(pw, pw2);
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
            return "redirect:/admin/users";
        }
        AppUser u = new AppUser();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(pw));
        u.setRole(role);
        users.save(u);
        ra.addFlashAttribute("flash", ms.getMessage("users.added", null, locale));
        return "redirect:/admin/users";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes ra, Locale locale) {
        AppUser u = users.findById(id).orElse(null);
        String err = editable(u);
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
            return "redirect:/admin/users";
        }
        model.addAttribute("u", u);
        return "user-edit";
    }

    @PostMapping("/{id}/update")
    @Transactional
    public String update(@PathVariable Long id, @RequestParam(required = false) String username,
                         @RequestParam(required = false) String role, RedirectAttributes ra, Locale locale) {
        AppUser u = users.findById(id).orElse(null);
        String err = editable(u);
        if (err == null) err = checkName(username, u);
        if (err == null && (role == null || !ROLES.contains(role))) err = "users.err.role";
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
            return u == null || u.getRole().equals("ADMIN") ? "redirect:/admin/users" : "redirect:/admin/users/" + id + "/edit";
        }
        String oldName = u.getUsername();
        boolean changed = !oldName.equals(username) || !u.getRole().equals(role);
        u.setUsername(username);
        u.setRole(role);
        users.save(u);
        if (changed) logout(oldName);
        ra.addFlashAttribute("flash", ms.getMessage("users.updated", null, locale));
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/password")
    public String password(@PathVariable Long id, HttpServletRequest req, RedirectAttributes ra, Locale locale) {
        AppUser u = users.findById(id).orElse(null);
        String err = editable(u);
        if (err == null) err = checkPassword(req.getParameter("password"), req.getParameter("password2"));
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
            return u == null || u.getRole().equals("ADMIN") ? "redirect:/admin/users" : "redirect:/admin/users/" + id + "/edit";
        }
        u.setPasswordHash(encoder.encode(req.getParameter("password")));
        users.save(u);
        logout(u.getUsername());
        ra.addFlashAttribute("flash", ms.getMessage("users.pwchanged", null, locale));
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra, Locale locale) {
        AppUser u = users.findById(id).orElse(null);
        String err = editable(u);
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
        } else {
            users.delete(u);
            logout(u.getUsername());
            ra.addFlashAttribute("flash", ms.getMessage("users.deleted", null, locale));
        }
        return "redirect:/admin/users";
    }

    private String checkName(String name, AppUser self) {
        if (name == null || !NAME.matcher(name).matches()) return "users.err.name";
        boolean taken = users.findByUsername(name)
            .filter(o -> self == null || !o.getId().equals(self.getId())).isPresent();
        return taken ? "users.err.exists" : null;
    }

    private String checkPassword(String pw, String pw2) {
        if (pw == null || pw.length() < PW_MIN || pw.length() > PW_MAX || !pw.equals(pw.strip())) return "users.err.pw";
        return pw.equals(pw2) ? null : "users.err.pw2";
    }

    private String editable(AppUser u) {
        if (u == null) return "users.err.notfound";
        return ROLES.contains(u.getRole()) ? null : "users.err.admin";
    }

    private void logout(String username) {
        for (Object p : sessions.getAllPrincipals()) {
            if (p instanceof UserDetails d && d.getUsername().equalsIgnoreCase(username)) {
                sessions.getAllSessions(p, false).forEach(SessionInformation::expireNow);
            }
        }
    }
}
