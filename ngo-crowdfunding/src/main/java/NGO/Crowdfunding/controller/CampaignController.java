
package NGO.Crowdfunding.controller;

import NGO.Crowdfunding.entity.Campaign;
import NGO.Crowdfunding.entity.User;
import NGO.Crowdfunding.repository.CampaignRepository;
import NGO.Crowdfunding.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Controller
public class CampaignController {

    private final CampaignRepository campaignRepository;
    private final UserRepository userRepository;

    private final Path uploadDirectory =
            Paths.get(
                    System.getProperty("user.dir"),
                    "uploads",
                    "campaign-images"
            );

    public CampaignController(
            CampaignRepository campaignRepository,
            UserRepository userRepository) {

        this.campaignRepository = campaignRepository;
        this.userRepository = userRepository;
    }

    // Check NGO verification status
    private boolean isVerified(User user) {

        if (user == null || user.getVerificationStatus() == null) {
            return false;
        }

        String status = user.getVerificationStatus()
                .trim()
                .toUpperCase();

        return status.equals("VERIFIED")
                || status.equals("APPROVED");
    }

    // Campaigns Page
    @GetMapping("/campaigns")
    public String campaigns(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user != null) {
            model.addAttribute("loggedInUser", user);
        }

        model.addAttribute("campaigns", campaignRepository.findAll());

        return "campaigns";
    }

    // NGO My Campaigns
    @GetMapping("/my-campaigns")
    public String myCampaigns(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        model.addAttribute("loggedInUser", user);

        model.addAttribute(
                "campaigns",
                campaignRepository.findByNgoEmail(user.getEmail())
        );

        return "my-campaigns";
    }

    // Create Campaign Page
    @GetMapping("/campaigns/create")
    public String createCampaignPage(
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        // Fetch latest NGO record from database
        User currentUser =
                userRepository.findById(user.getId()).orElse(null);

        if (currentUser == null) {
            session.invalidate();
            return "redirect:/login";
        }

        // Refresh session with latest database user
        session.setAttribute("loggedInUser", currentUser);

        model.addAttribute("loggedInUser", currentUser);

        // Check current verification status
        if (!isVerified(currentUser)) {

            model.addAttribute(
                    "message",
                    "Your NGO account is pending verification. You cannot create campaigns yet."
            );

            return "verification-pending";
        }

        return "create-campaign";
    }

    // Create Campaign
    @PostMapping("/campaigns/create")
    public String createCampaign(
            @ModelAttribute Campaign campaign,
            @RequestParam(
                    value = "campaignImage",
                    required = false
            ) MultipartFile campaignImage,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        // Fetch latest user from database
        User currentUser =
                userRepository.findById(user.getId()).orElse(null);

        if (currentUser == null) {
            session.invalidate();
            return "redirect:/login";
        }

        // Refresh session
        session.setAttribute("loggedInUser", currentUser);

        // Verification check
        if (!isVerified(currentUser)) {
            return "redirect:/campaigns/create";
        }

        try {

            // Save campaign image
            String imagePath = saveCampaignImage(campaignImage);

            if (imagePath != null) {
                campaign.setImagePath(imagePath);
            }

            // NGO details
            campaign.setNgoEmail(currentUser.getEmail());

            // Initial raised amount
            campaign.setRaisedAmount(0);

            // Save campaign
            campaignRepository.save(campaign);

            System.out.println(
                    "CAMPAIGN CREATED BY NGO: "
                            + currentUser.getEmail()
            );

            return "redirect:/campaigns";

        } catch (IOException e) {

            model.addAttribute("loggedInUser", currentUser);

            model.addAttribute(
                    "message",
                    "Campaign image upload failed. Please try again."
            );

            return "create-campaign";
        }
    }

    // Edit Campaign Page
    @GetMapping("/campaigns/edit/{id}")
    public String editCampaign(
            @PathVariable Long id,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        Campaign campaign =
                campaignRepository.findById(id).orElse(null);

        if (campaign == null ||
                !user.getEmail().equalsIgnoreCase(campaign.getNgoEmail())) {

            return "redirect:/my-campaigns";
        }

        model.addAttribute("loggedInUser", user);
        model.addAttribute("campaign", campaign);

        return "edit-campaign";
    }

    // Update Campaign
    @PostMapping("/campaigns/edit")
    public String updateCampaign(
            @ModelAttribute Campaign campaign,
            @RequestParam(
                    value = "campaignImage",
                    required = false
            ) MultipartFile campaignImage,
            HttpSession session) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        Campaign existingCampaign =
                campaignRepository.findById(campaign.getId()).orElse(null);

        if (existingCampaign != null &&
                user.getEmail().equalsIgnoreCase(
                        existingCampaign.getNgoEmail())) {

            existingCampaign.setTitle(campaign.getTitle());
            existingCampaign.setDescription(campaign.getDescription());
            existingCampaign.setGoalAmount(campaign.getGoalAmount());

            try {

                String imagePath = saveCampaignImage(campaignImage);

                // Update image only if a new image was uploaded
                if (imagePath != null) {
                    existingCampaign.setImagePath(imagePath);
                }

                campaignRepository.save(existingCampaign);

            } catch (IOException e) {

                return "redirect:/campaigns/edit/"
                        + campaign.getId()
                        + "?imageError";
            }
        }

        return "redirect:/my-campaigns";
    }

    // Delete Campaign
    @GetMapping("/campaigns/delete/{id}")
    public String deleteCampaign(
            @PathVariable Long id,
            HttpSession session) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user == null || !"NGO".equals(user.getRole())) {
            return "redirect:/campaigns";
        }

        Campaign campaign =
                campaignRepository.findById(id).orElse(null);

        if (campaign != null &&
                user.getEmail().equalsIgnoreCase(
                        campaign.getNgoEmail())) {

            campaignRepository.delete(campaign);
        }

        return "redirect:/my-campaigns";
    }

    // Campaign Image Upload
    private String saveCampaignImage(MultipartFile image)
            throws IOException {

        if (image == null || image.isEmpty()) {
            return null;
        }

        // Maximum 5 MB
        if (image.getSize() > 5 * 1024 * 1024) {
            throw new IOException("Image size exceeds 5 MB");
        }

        String originalFilename = image.getOriginalFilename();

        if (originalFilename == null ||
                !originalFilename.contains(".")) {

            throw new IOException("Invalid image filename");
        }

        String extension = originalFilename
                .substring(originalFilename.lastIndexOf("."))
                .toLowerCase();

        // Allowed image formats
        if (!extension.equals(".jpg") &&
                !extension.equals(".jpeg") &&
                !extension.equals(".png") &&
                !extension.equals(".webp")) {

            throw new IOException("Invalid image format");
        }

        // Create upload directory
        Files.createDirectories(uploadDirectory);

        // Unique image name
        String uniqueFilename =
                UUID.randomUUID() + extension;

        Path filePath =
                uploadDirectory.resolve(uniqueFilename);

        // Save file
        Files.copy(image.getInputStream(), filePath);

        // Image URL
        return "/uploads/campaign-images/" + uniqueFilename;
    }
}
