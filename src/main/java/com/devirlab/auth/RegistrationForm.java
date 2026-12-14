package com.devirlab.auth;

import com.devirlab.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Form data for US-01 registration: full name, university email, password and role.
 * academicTitle is optional and only used for ACADEMIC_ADVISOR.
 */
public class RegistrationForm {

    @NotBlank(message = "Ad soyad zorunludur.")
    @Size(max = 100, message = "Ad soyad en fazla 100 karakter olabilir.")
    private String fullName;

    @NotBlank(message = "E-posta zorunludur.")
    @Email(message = "Geçerli bir e-posta adresi gir.")
    private String email;

    @NotBlank(message = "Şifre zorunludur.")
    @Size(min = 8, max = 72, message = "En az 8 karakter kullan. Şifren çok uzunsa kısalt.")
    private String password;

    @NotBlank(message = "Şifreyi tekrar gir.")
    private String confirmPassword;

    @NotNull(message = "Bir rol seç.")
    private UserRole role;

    @Size(max = 60, message = "Akademik unvan en fazla 60 karakter olabilir.")
    private String academicTitle;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public String getAcademicTitle() {
        return academicTitle;
    }

    public void setAcademicTitle(String academicTitle) {
        this.academicTitle = academicTitle;
    }
}
