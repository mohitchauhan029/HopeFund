
package NGO.Crowdfunding.controller;

import NGO.Crowdfunding.entity.User;
import NGO.Crowdfunding.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.List;

@Controller
public class AuthController {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    @GetMapping("/register")
    public String showRegisterPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @ModelAttribute User user,
            @RequestParam(value = "document", required = false) MultipartFile document,
            HttpSession session) {

        try {

            // Basic validation
            if (user.getName() == null || user.getName().trim().isEmpty()
                    || user.getEmail() == null || user.getEmail().trim().isEmpty()
                    || user.getPassword() == null || user.getPassword().isEmpty()
                    || user.getRole() == null || user.getRole().trim().isEmpty()) {

                return "redirect:/register?emptyFields";
            }

            user.setName(user.getName().trim());
            user.setEmail(user.getEmail().trim().toLowerCase());

            // Email validation
            if (!user.getEmail().matches(
                    "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {

                return "redirect:/register?invalidEmail";
            }

            // Password validation
            if (user.getPassword().length() < 6) {
                return "redirect:/register?weakPassword";
            }

            // Duplicate email check
            if (userRepository.existsByEmailIgnoreCase(user.getEmail())) {
                return "redirect:/register?emailExists";
            }

            String role = user.getRole().trim().toUpperCase();

            if (role.equals("DONOR") || role.equals("DONAR")) {

                user.setRole("DONAR");
                user.setVerificationStatus("APPROVED");

            } else if (role.equals("NGO")) {

                user.setRole("NGO");
                user.setVerificationStatus("PENDING");

                // NGO document required
                if (document == null || document.isEmpty()) {
                    return "redirect:/register?documentRequired";
                }

                String originalFileName = document.getOriginalFilename();

                if (originalFileName == null || !originalFileName.contains(".")) {
                    return "redirect:/register?invalidDocument";
                }

                String extension = originalFileName
                        .substring(originalFileName.lastIndexOf(".") + 1)
                        .toLowerCase();

                if (!extension.equals("pdf")
                        && !extension.equals("jpg")
                        && !extension.equals("jpeg")
                        && !extension.equals("png")) {

                    return "redirect:/register?invalidDocument";
                }

                // Upload folder
                String uploadDir = System.getProperty("user.dir")
                        + File.separator + "uploads";

                File directory = new File(uploadDir);

                if (!directory.exists()) {
                    boolean created = directory.mkdirs();

                    if (!created && !directory.exists()) {
                        throw new IOException("Uploads folder could not be created");
                    }
                }

                // Unique file name
                String fileName = UUID.randomUUID()
                        + "_" + originalFileName.replaceAll("[^a-zA-Z0-9._-]", "_");

                File destination = new File(directory, fileName);

                document.transferTo(destination);

                user.setVerificationDocument(fileName);

                System.out.println("NGO DOCUMENT SAVED: "
                        + destination.getAbsolutePath());

            } else {

                return "redirect:/register?invalidRole";
            }

            // Hash password before saving
            user.setPassword(passwordEncoder.encode(user.getPassword()));

            // Save new user
            userRepository.save(user);

            // AUTO LOGIN AFTER REGISTRATION
            session.setAttribute("loggedInUser", user);

            System.out.println("REGISTRATION SUCCESSFUL: " + user.getEmail());
            System.out.println("AUTO LOGIN SUCCESSFUL: " + user.getName());

            // Redirect to Home page
            return "redirect:/";

        } catch (IOException | RuntimeException e) {

            System.out.println("REGISTRATION FAILED!");
            e.printStackTrace();

            return "redirect:/register?error";
        }
    }

    @GetMapping("/login")
    public String showLoginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String loginUser(
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            HttpSession session) {

        if (email == null || email.trim().isEmpty()
                || password == null || password.isEmpty()) {

            return "redirect:/login?emptyFields";
        }

        email = email.trim();

        // Fetch all accounts with same email
        List<User> users = userRepository.findAllByEmailIgnoreCase(email);

        if (users.isEmpty()) {
            return "redirect:/login?error";
        }

        // Check entered password against matching accounts
        for (User user : users) {

            String storedPassword = user.getPassword();

            if (storedPassword == null) {
                continue;
            }

            boolean passwordMatches;

            // BCrypt password check
            if (storedPassword.startsWith("$2")) {

                passwordMatches = passwordEncoder.matches(
                        password, storedPassword);

            } else {

                // Old plain-text password check
                passwordMatches = storedPassword.equals(password);

                // Upgrade old password to BCrypt after successful login
                if (passwordMatches) {

                    user.setPassword(passwordEncoder.encode(password));
                    userRepository.save(user);

                    System.out.println("OLD PASSWORD UPGRADED TO BCrypt");
                }
            }

            if (passwordMatches) {

                session.setAttribute("loggedInUser", user);

                System.out.println("LOGIN SUCCESSFUL: " + user.getEmail());

                return "redirect:/";
            }
        }

        return "redirect:/login?error";
    }

    @GetMapping("/logout")
    public String logoutUser(HttpSession session) {

        session.invalidate();

        return "redirect:/";
    }
}
