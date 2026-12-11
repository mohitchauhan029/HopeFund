
package NGO.Crowdfunding.controller;

import NGO.Crowdfunding.entity.Admin;
import NGO.Crowdfunding.entity.User;
import NGO.Crowdfunding.repository.AdminRepository;
import NGO.Crowdfunding.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Controller
public class AdminController {

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public AdminController(UserRepository userRepository,
                           AdminRepository adminRepository,
                           BCryptPasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/admin/login")
    public String adminLoginPage() {
        return "admin-login";
    }

    @PostMapping("/admin/login")
    public String adminLogin(@RequestParam String email,
                             @RequestParam String password,
                             HttpSession session) {

        Admin admin = adminRepository.findByEmail(email).orElse(null);

        if (admin != null &&
                passwordEncoder.matches(password, admin.getPassword())) {

            session.setAttribute("adminLoggedIn", true);
            session.setAttribute("adminEmail", admin.getEmail());

            return "redirect:/admin";
        }

        return "redirect:/admin/login?error";
    }

    @GetMapping("/admin/logout")
    public String adminLogout(HttpSession session) {
        session.removeAttribute("adminLoggedIn");
        session.removeAttribute("adminEmail");
        return "redirect:/admin/login";
    }

    @GetMapping("/admin")
    public String adminPage(HttpSession session, Model model) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return "redirect:/admin/login";
        }

        model.addAttribute("ngos",
                userRepository.findAll().stream()
                        .filter(user -> "NGO".equals(user.getRole()))
                        .toList());

        return "admin";
    }

    // View NGO Uploaded Document
    @GetMapping("/admin/document/{id}")
    public ResponseEntity<Resource> viewDocument(
            @PathVariable Long id,
            HttpSession session) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return ResponseEntity.status(401).build();
        }

        User user = userRepository.findById(id).orElse(null);

        if (user == null ||
                !"NGO".equals(user.getRole()) ||
                user.getVerificationDocument() == null ||
                user.getVerificationDocument().isEmpty()) {

            return ResponseEntity.notFound().build();
        }

        try {
            Path uploadFolder = Paths.get("uploads")
                    .toAbsolutePath()
                    .normalize();

            Path filePath = uploadFolder
                    .resolve(user.getVerificationDocument())
                    .normalize();

            if (!filePath.startsWith(uploadFolder) ||
                    !Files.exists(filePath)) {

                return ResponseEntity.notFound().build();
            }

            byte[] fileBytes = Files.readAllBytes(filePath);

            String contentType = Files.probeContentType(filePath);

            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            Resource resource = new ByteArrayResource(fileBytes);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(resource);

        } catch (IOException e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/admin/verify")
    public String verifyNGO(@RequestParam Long id, HttpSession session) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return "redirect:/admin/login";
        }

        User user = userRepository.findById(id).orElse(null);

        if (user != null && "NGO".equals(user.getRole())) {
            user.setVerificationStatus("VERIFIED");
            userRepository.save(user);
        }

        return "redirect:/admin";
    }

    @PostMapping("/admin/reject")
    public String rejectNGO(@RequestParam Long id, HttpSession session) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return "redirect:/admin/login";
        }

        User user = userRepository.findById(id).orElse(null);

        if (user != null && "NGO".equals(user.getRole())) {
            user.setVerificationStatus("REJECTED");
            userRepository.save(user);
        }

        return "redirect:/admin";
    }

    // Change Password Page
    @GetMapping("/admin/change-password")
    public String changePasswordPage(HttpSession session) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return "redirect:/admin/login";
        }

        return "admin-change-password";
    }

    // Update Admin Password
    @PostMapping("/admin/change-password")
    public String changePassword(
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            HttpSession session,
            Model model) {

        if (!Boolean.TRUE.equals(session.getAttribute("adminLoggedIn"))) {
            return "redirect:/admin/login";
        }

        String adminEmail = (String) session.getAttribute("adminEmail");

        Admin admin = adminRepository.findByEmail(adminEmail).orElse(null);

        if (admin == null) {
            return "redirect:/admin/login";
        }

        if (!passwordEncoder.matches(currentPassword, admin.getPassword())) {
            model.addAttribute("error", "Current password is incorrect!");
            return "admin-change-password";
        }

        if (newPassword.length() < 8) {
            model.addAttribute("error", "New password must be at least 8 characters!");
            return "admin-change-password";
        }

        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("error", "New password and confirm password do not match!");
            return "admin-change-password";
        }

        admin.setPassword(passwordEncoder.encode(newPassword));
        adminRepository.save(admin);

        model.addAttribute("success", "Password changed successfully!");
        return "admin-change-password";
    }
}
