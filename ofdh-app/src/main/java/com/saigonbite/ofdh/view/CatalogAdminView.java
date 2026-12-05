package com.saigonbite.ofdh.view;

import com.saigonbite.ofdh.controller.CatalogAdminController;
import com.saigonbite.ofdh.domain.BusinessRuleException;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Admin Brands & Menu Items management (/admin/catalog). Author: 523H0009.
 */
@Controller
@RequestMapping("/admin/catalog")
public class CatalogAdminView {
    private final CatalogAdminController controller;

    public CatalogAdminView(CatalogAdminController controller) {
        this.controller = controller;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("brands", controller.listBrands());
        model.addAttribute("items", controller.listMenuItems());
        model.addAttribute("hubs", controller.listHubs());
        model.addAttribute("images", controller.availableDishImages());
        model.addAttribute("tagOptions", List.of("", "Best Seller", "Signature", "Spicy", "Vegetarian", "Healthy"));
        return "admin-catalog";
    }

    @PostMapping("/brands")
    public String createBrand(@RequestParam String name, @RequestParam String cuisine, RedirectAttributes ra) {
        try {
            controller.createBrand(name, cuisine);
            ra.addFlashAttribute("message", "Brand '" + name.trim() + "' added.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }

    @PostMapping("/brands/{brandId}")
    public String updateBrand(@PathVariable Long brandId, @RequestParam String name, @RequestParam String cuisine,
                              RedirectAttributes ra) {
        try {
            controller.updateBrand(brandId, name, cuisine);
            ra.addFlashAttribute("message", "Brand updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }

    @PostMapping("/brands/{brandId}/status")
    public String setBrandStatus(@PathVariable Long brandId, @RequestParam boolean active, RedirectAttributes ra) {
        try {
            controller.setBrandStatus(brandId, active);
            ra.addFlashAttribute("message", active ? "Brand reactivated." : "Brand archived.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }

    @PostMapping("/items")
    public String createItem(@RequestParam Long brandId, @RequestParam String nameVi, @RequestParam String nameEn,
                             @RequestParam(required = false) String description, @RequestParam long price,
                             @RequestParam(required = false) String imagePath,
                             @RequestParam(required = false) String tags,
                             @RequestParam(required = false) List<Long> hubIds,
                             RedirectAttributes ra) {
        try {
            controller.createMenuItem(brandId, nameVi, nameEn, description, price, imagePath, tags, hubIds);
            ra.addFlashAttribute("message", "Dish '" + nameEn.trim() + "' added to the menu.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }

    @PostMapping("/items/{itemId}")
    public String updateItem(@PathVariable Long itemId, @RequestParam Long brandId, @RequestParam String nameVi,
                             @RequestParam String nameEn, @RequestParam(required = false) String description,
                             @RequestParam long price, @RequestParam(required = false) String imagePath,
                             @RequestParam(required = false) String tags,
                             @RequestParam(required = false) List<Long> hubIds,
                             RedirectAttributes ra) {
        try {
            controller.updateMenuItem(itemId, brandId, nameVi, nameEn, description, price, imagePath, tags, hubIds);
            ra.addFlashAttribute("message", "Menu item updated.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }

    @PostMapping("/items/{itemId}/status")
    public String setItemStatus(@PathVariable Long itemId, @RequestParam boolean active, RedirectAttributes ra) {
        try {
            controller.setMenuItemStatus(itemId, active);
            ra.addFlashAttribute("message", active ? "Menu item reactivated." : "Menu item archived.");
        } catch (BusinessRuleException e) {
            ra.addFlashAttribute("errors", e.getReasons());
        }
        return "redirect:/admin/catalog";
    }
}
