package com.factory.andon.web;

import com.factory.andon.model.Technician;
import com.factory.andon.repo.TechnicianRepository;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TechnicianSuggestController {
    private static final int MAX_Q = 100;
    private static final int FETCH = 30;
    private static final int SHOW = 8;

    public record Item(String code, String name) {}

    private final TechnicianRepository technicians;

    public TechnicianSuggestController(TechnicianRepository technicians) {
        this.technicians = technicians;
    }

    @GetMapping(value = "/technicians/suggest", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Item>> suggest(@RequestParam(required = false) String q) {
        String kw = q == null ? "" : q.trim();
        List<Item> out = List.of();
        if (!kw.isEmpty() && kw.length() <= MAX_Q) {
            String f = fold(kw);
            out = technicians
                .findByEmpCodeContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(kw, kw, PageRequest.of(0, FETCH))
                .stream()
                .sorted(Comparator.comparingInt((Technician t) -> starts(t, f) ? 0 : 1))
                .limit(SHOW)
                .map(t -> new Item(t.getEmpCode(), t.getFullName()))
                .toList();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(out);
    }

    private static boolean starts(Technician t, String foldedKw) {
        return fold(t.getEmpCode()).startsWith(foldedKw) || fold(t.getFullName()).startsWith(foldedKw);
    }

    
    static String fold(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }
}
