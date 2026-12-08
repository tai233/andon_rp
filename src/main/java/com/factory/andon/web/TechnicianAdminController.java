package com.factory.andon.web;

import com.factory.andon.model.Technician;
import com.factory.andon.repo.TechnicianRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/technicians")
public class TechnicianAdminController {
    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9._-]{1,30}$");
    private static final int NAME_MIN = 2, NAME_MAX = 100, MAX_BULK = 1000;

    private final TechnicianRepository technicians;
    private final MessageSource ms;

    public TechnicianAdminController(TechnicianRepository technicians, MessageSource ms) {
        this.technicians = technicians;
        this.ms = ms;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, Model model) {
        String kw = q == null ? "" : q.trim();
        List<Technician> all = technicians.findAllByOrderByFullNameAsc();
        List<Technician> shown = kw.isEmpty() ? all
            : technicians.findByEmpCodeContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(
                kw, kw, Pageable.unpaged());
        model.addAttribute("items", shown);
        model.addAttribute("total", all.size());
        model.addAttribute("q", kw.isEmpty() ? null : kw);
        return "technicians";
    }

    @PostMapping
    public String add(@RequestParam(required = false) String empCode,
                      @RequestParam(required = false) String fullName,
                      @RequestParam(required = false) String department,
                      @RequestParam(required = false) String jobTitle,
                      RedirectAttributes ra, Locale locale) {
        String code = empCode == null ? null : empCode.strip();
        String name = cleanName(fullName);
        String dept = blankToNull(cleanName(department));
        String job = blankToNull(cleanName(jobTitle));
        String err = check(code, name, dept, job, null);
        if (err == null) {
            Technician t = new Technician();
            t.setEmpCode(code);
            t.setFullName(name);
            t.setDepartment(dept);
            t.setJobTitle(job);
            try {
                technicians.save(t);
            } catch (DataIntegrityViolationException ex) {
                err = "tech.err.exists";
            }
        }
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
        } else {
            ra.addFlashAttribute("flash", ms.getMessage("tech.added", null, locale));
        }
        return "redirect:/admin/technicians";
    }

    
    @PostMapping("/bulk")
    public String bulk(@RequestParam(required = false) String lines, RedirectAttributes ra, Locale locale) {
        int added = 0;
        List<String> skipped = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] rows = lines == null ? new String[0] : lines.split("\\R");
        for (int i = 0; i < rows.length && i < MAX_BULK; i++) {
            String row = rows[i].trim();
            if (row.isEmpty()) continue;
            String[] parts = row.split("[,;\\t]", 4);
            String code = parts[0].trim();
            String name = parts.length > 1 ? cleanName(parts[1]) : "";
            String dept = parts.length > 2 ? blankToNull(cleanName(parts[2])) : null;
            String job = parts.length > 3 ? blankToNull(cleanName(parts[3])) : null;
            boolean ok = check(code, name, dept, job, null) == null && seen.add(code.toLowerCase(Locale.ROOT));
            if (ok) {
                Technician t = new Technician();
                t.setEmpCode(code);
                t.setFullName(name);
                t.setDepartment(dept);
                t.setJobTitle(job);
                try {
                    technicians.save(t);
                    added++;
                    continue;
                } catch (DataIntegrityViolationException ex) {
                }
            }
            skipped.add(code.length() > 30 ? code.substring(0, 30) : code);
        }
        if (added > 0) {
            ra.addFlashAttribute("flash", ms.getMessage("tech.bulk.added", new Object[]{added}, locale));
        }
        if (!skipped.isEmpty()) {
            String shownList = String.join(", ", skipped.subList(0, Math.min(skipped.size(), 8)))
                + (skipped.size() > 8 ? ", ..." : "");
            ra.addFlashAttribute("flashErr",
                ms.getMessage("tech.bulk.skipped", new Object[]{skipped.size(), shownList}, locale));
        } else if (added == 0) {
            ra.addFlashAttribute("flashErr", ms.getMessage("tech.bulk.none", null, locale));
        }
        return "redirect:/admin/technicians";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes ra, Locale locale) {
        Technician t = technicians.findById(id).orElse(null);
        if (t == null) {
            ra.addFlashAttribute("flashErr", ms.getMessage("tech.err.notfound", null, locale));
            return "redirect:/admin/technicians";
        }
        model.addAttribute("t", t);
        return "technician-edit";
    }

    @PostMapping("/{id}/update")
    public String update(@PathVariable Long id,
                         @RequestParam(required = false) String empCode,
                         @RequestParam(required = false) String fullName,
                         @RequestParam(required = false) String department,
                         @RequestParam(required = false) String jobTitle,
                         RedirectAttributes ra, Locale locale) {
        Technician t = technicians.findById(id).orElse(null);
        if (t == null) {
            ra.addFlashAttribute("flashErr", ms.getMessage("tech.err.notfound", null, locale));
            return "redirect:/admin/technicians";
        }
        String code = empCode == null ? null : empCode.strip();
        String name = cleanName(fullName);
        String dept = blankToNull(cleanName(department));
        String job = blankToNull(cleanName(jobTitle));
        String err = check(code, name, dept, job, t);
        if (err == null) {
            t.setEmpCode(code);
            t.setFullName(name);
            t.setDepartment(dept);
            t.setJobTitle(job);
            try {
                technicians.saveAndFlush(t);
            } catch (DataIntegrityViolationException ex) {
                err = "tech.err.exists";
            }
        }
        if (err != null) {
            ra.addFlashAttribute("flashErr", ms.getMessage(err, null, locale));
            return "redirect:/admin/technicians/" + id + "/edit";
        }
        ra.addFlashAttribute("flash", ms.getMessage("tech.updated", null, locale));
        return "redirect:/admin/technicians";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra, Locale locale) {
        Technician t = technicians.findById(id).orElse(null);
        if (t == null) {
            ra.addFlashAttribute("flashErr", ms.getMessage("tech.err.notfound", null, locale));
        } else {
            technicians.delete(t);
            ra.addFlashAttribute("flash", ms.getMessage("tech.deleted", null, locale));
        }
        return "redirect:/admin/technicians";
    }

    private String check(String code, String name, String dept, String job, Technician self) {
        if (code == null || !CODE.matcher(code).matches()) return "tech.err.code";
        if (name == null || name.length() < NAME_MIN || name.length() > NAME_MAX) return "tech.err.name";
        if ((dept != null && dept.length() > NAME_MAX) || (job != null && job.length() > NAME_MAX)) return "tech.err.long";
        boolean taken = technicians.findByEmpCodeIgnoreCase(code)
            .filter(o -> self == null || !o.getId().equals(self.getId())).isPresent();
        return taken ? "tech.err.exists" : null;
    }

    
    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String cleanName(String s) {
        return s == null ? null : s.strip().replaceAll("\\s+", " ");
    }
}
