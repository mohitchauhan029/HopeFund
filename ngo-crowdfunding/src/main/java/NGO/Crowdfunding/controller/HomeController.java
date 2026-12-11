package NGO.Crowdfunding.controller;

import NGO.Crowdfunding.entity.User;
import jakarta.servlet.http.HttpSession;
import NGO.Crowdfunding.repository.CampaignRepository;
import NGO.Crowdfunding.repository.DonationRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import NGO.Crowdfunding.entity.Campaign;
import NGO.Crowdfunding.repository.UserRepository;

@Controller
public class HomeController {

    private final CampaignRepository campaignRepository;
    private final DonationRepository donationRepository;
    private final UserRepository userRepository;

    public HomeController(CampaignRepository campaignRepository,
                          DonationRepository donationRepository,
                          UserRepository userRepository) {

        this.campaignRepository = campaignRepository;
        this.donationRepository = donationRepository;
        this.userRepository = userRepository;
    }


    @GetMapping("/")
    public String home(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        System.out.println("HOME USER: " + user);

        if (user != null) {
            model.addAttribute("loggedInUser", user);
        }

        model.addAttribute("totalCampaigns", campaignRepository.count());

        double totalRaised = campaignRepository.findAll()
                .stream()
                .mapToDouble(Campaign::getRaisedAmount)
                .sum();

        model.addAttribute("totalRaised", totalRaised);
        model.addAttribute("totalDonations", donationRepository.count());
        model.addAttribute("totalNGOs",
                userRepository.findAll().stream()
                        .filter(u -> "NGO".equals(u.getRole()))
                        .count());

        return "home";
    }

    @GetMapping("/about")
    public String about(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user != null) {
            model.addAttribute("loggedInUser", user);
        }

        return "about";
    }

    @GetMapping("/contact")
    public String contact(HttpSession session, Model model) {

        User user = (User) session.getAttribute("loggedInUser");

        if (user != null) {
            model.addAttribute("loggedInUser", user);
        }

        return "contact";
    }

}
