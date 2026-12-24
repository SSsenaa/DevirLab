package com.devirlab.bookmark;

import com.devirlab.auth.CurrentUserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** US-27: the "Kaydet" button in the project details. */
@Controller
public class BookmarkController {

    private final BookmarkService bookmarkService;
    private final CurrentUserService currentUserService;

    public BookmarkController(BookmarkService bookmarkService, CurrentUserService currentUserService) {
        this.bookmarkService = bookmarkService;
        this.currentUserService = currentUserService;
    }

    /** US-28 (TASK-34): the "Kaydettiklerim" page lists the user's bookmarked projects. */
    @GetMapping("/bookmarks")
    public String savedProjects(Model model) {
        model.addAttribute("bookmarks", bookmarkService.savedBookmarks(currentUserService.requireCurrentUser()));
        return "bookmark/list";
    }

    /** US-28 (TASK-35): "Kaldır" on the "Kaydettiklerim" page. */
    @PostMapping("/bookmarks/{id}/remove")
    public String remove(@PathVariable String id, RedirectAttributes redirectAttributes) {
        String title = bookmarkService.remove(currentUserService.requireCurrentUser(), id);
        redirectAttributes.addFlashAttribute("notice", "\"" + title + "\" kaydettiklerinden kaldırıldı.");
        return "redirect:/bookmarks";
    }

    @PostMapping("/projects/{id}/bookmark")
    public String save(@PathVariable String id, RedirectAttributes redirectAttributes) {
        boolean created;
        try {
            created = bookmarkService.save(currentUserService.requireCurrentUser(), id);
        } catch (DataIntegrityViolationException e) {
            created = false; // a double click: the other request has just saved the project
        }
        redirectAttributes.addFlashAttribute("bookmarkNotice",
                created ? "Proje kaydedildi." : "Bu proje zaten kayıtlı.");
        // "proje" opens the details of the same project again
        redirectAttributes.addAttribute("koleksiyon", "kampus");
        redirectAttributes.addAttribute("proje", id);
        return "redirect:/";
    }
}
