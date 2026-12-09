package com.devirlab.web;

import org.springframework.stereotype.Component;

@Component
public class CatalogLabels {
    public String display(String name) {
        return switch (name) {
            case "Faculty of Engineering" -> "Mühendislik Fakültesi";
            case "Faculty of Education" -> "Eğitim Fakültesi";
            case "Faculty of Communication" -> "İletişim Fakültesi";
            case "Course Project" -> "Ders Projesi";
            case "Graduation Project" -> "Bitirme Projesi";
            case "Competition Project" -> "Yarışma Projesi";
            default -> name;
        };
    }
}
