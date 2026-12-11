
package NGO.Crowdfunding.controller;

import NGO.Crowdfunding.entity.Campaign;
import NGO.Crowdfunding.entity.Donation;
import NGO.Crowdfunding.entity.User;
import NGO.Crowdfunding.repository.CampaignRepository;
import NGO.Crowdfunding.repository.DonationRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class DonationController {

    private final DonationRepository donationRepository;
    private final CampaignRepository campaignRepository;
    private final RestClient restClient;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    public DonationController(
            DonationRepository donationRepository,
            CampaignRepository campaignRepository) {

        this.donationRepository = donationRepository;
        this.campaignRepository = campaignRepository;
        this.restClient = RestClient.builder().build();
    }

    // ================= DONATION PAGE =================

    @GetMapping("/donate")
    public String donatePage(
            @RequestParam Long campaignId,
            Model model) {

        Campaign campaign = campaignRepository
                .findById(campaignId)
                .orElse(null);

        if (campaign == null) {
            return "redirect:/campaigns";
        }

        model.addAttribute("campaign", campaign);
        model.addAttribute("razorpayKeyId", razorpayKeyId);

        return "donate";
    }

    // ================= CREATE RAZORPAY ORDER =================

    @PostMapping("/create-razorpay-order")
    @ResponseBody
    public Map<String, Object> createRazorpayOrder(
            @RequestParam Long campaignId,
            @RequestParam String donorName,
            @RequestParam double amount,
            HttpSession session) {

        Campaign campaign = campaignRepository
                .findById(campaignId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Campaign not found"));

        double remaining =
                campaign.getGoalAmount() - campaign.getRaisedAmount();

        if (donorName == null
                || donorName.trim().isEmpty()
                || !Double.isFinite(amount)
                || amount < 1
                || amount > remaining) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid donation amount or donor name");
        }

        Donation donation = new Donation();

        donation.setCampaignId(campaignId);
        donation.setDonorName(donorName.trim());
        donation.setAmount(amount);
        donation.setPaymentStatus("PENDING");
        donation.setDonationDate(LocalDateTime.now());

        User loggedInUser =
                (User) session.getAttribute("loggedInUser");

        if (loggedInUser != null
                && "DONAR".equalsIgnoreCase(loggedInUser.getRole())) {

            donation.setDonorEmail(loggedInUser.getEmail());
        }

        donationRepository.save(donation);

        try {

            long amountInPaise = Math.round(amount * 100);

            Map<String, Object> orderRequest = new HashMap<>();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "donation-" + donation.getId());

            Map<String, Object> orderResponse =
                    restClient.post()
                            .uri("https://api.razorpay.com/v1/orders")
                            .headers(headers ->
                                    headers.setBasicAuth(
                                            razorpayKeyId,
                                            razorpayKeySecret))
                            .body(orderRequest)
                            .retrieve()
                            .body(Map.class);

            if (orderResponse == null
                    || orderResponse.get("id") == null) {

                throw new RuntimeException(
                        "Razorpay order creation failed");
            }

            String orderId =
                    orderResponse.get("id").toString();

            donation.setRazorpayOrderId(orderId);
            donationRepository.save(donation);

            Map<String, Object> response = new HashMap<>();

            response.put("key", razorpayKeyId);
            response.put("orderId", orderId);
            response.put("amount", amountInPaise);
            response.put("currency", "INR");
            response.put("donorName", donation.getDonorName());

            return response;

        } catch (Exception e) {

            e.printStackTrace();

            donation.setPaymentStatus("FAILED");
            donationRepository.save(donation);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to create Razorpay order");
        }
    }

    // ================= VERIFY RAZORPAY PAYMENT =================

    @PostMapping("/verify-razorpay-payment")
    @ResponseBody
    public Map<String, Object> verifyRazorpayPayment(
            @RequestParam String razorpayOrderId,
            @RequestParam String razorpayPaymentId,
            @RequestParam String razorpaySignature) {

        Donation donation = donationRepository
                .findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Donation order not found"));

        if ("SUCCESS".equalsIgnoreCase(donation.getPaymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment already processed");
        }

        try {

            String payload =
                    razorpayOrderId + "|" + razorpayPaymentId;

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec secretKey =
                    new SecretKeySpec(
                            razorpayKeySecret.getBytes(
                                    StandardCharsets.UTF_8),
                            "HmacSHA256");

            mac.init(secretKey);

            byte[] generatedSignature =
                    mac.doFinal(payload.getBytes(
                            StandardCharsets.UTF_8));

            String expectedSignature =
                    bytesToHex(generatedSignature);

            if (!expectedSignature.equalsIgnoreCase(
                    razorpaySignature)) {

                donation.setPaymentStatus("FAILED");
                donationRepository.save(donation);

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid payment signature");
            }

            Map<String, Object> paymentDetails =
                    restClient.get()
                            .uri("https://api.razorpay.com/v1/payments/{id}",
                                    razorpayPaymentId)
                            .headers(headers ->
                                    headers.setBasicAuth(
                                            razorpayKeyId,
                                            razorpayKeySecret))
                            .retrieve()
                            .body(Map.class);

            if (paymentDetails == null) {
                throw new RuntimeException(
                        "Payment details not found");
            }

            String paymentOrderId =
                    String.valueOf(paymentDetails.get("order_id"));

            String paymentStatus =
                    String.valueOf(paymentDetails.get("status"));

            long paidAmount =
                    ((Number) paymentDetails.get("amount"))
                            .longValue();

            long expectedAmount =
                    Math.round(donation.getAmount() * 100);

            if (!razorpayOrderId.equals(paymentOrderId)
                    || paidAmount != expectedAmount
                    || !"captured".equals(paymentStatus)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Payment is not captured or amount mismatch");
            }

            Campaign campaign = campaignRepository
                    .findById(donation.getCampaignId())
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Campaign not found"));

            double remaining =
                    campaign.getGoalAmount()
                            - campaign.getRaisedAmount();

            if (donation.getAmount() > remaining) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Campaign goal reached");
            }

            donation.setRazorpayPaymentId(razorpayPaymentId);
            donation.setPaymentStatus("SUCCESS");
            donationRepository.save(donation);

            campaign.setRaisedAmount(
                    campaign.getRaisedAmount()
                            + donation.getAmount());

            campaignRepository.save(campaign);

            Map<String, Object> response = new HashMap<>();

            response.put("status", "SUCCESS");
            response.put("message",
                    "Donation completed successfully");

            return response;

        } catch (ResponseStatusException e) {
            throw e;

        } catch (Exception e) {

            e.printStackTrace();

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Payment verification failed");
        }
    }

    // ================= HEX CONVERSION =================

    private String bytesToHex(byte[] bytes) {

        StringBuilder result = new StringBuilder();

        for (byte b : bytes) {
            result.append(String.format("%02x", b));
        }

        return result.toString();
    }

    // ================= DONOR DASHBOARD =================

    @GetMapping("/donor-dashboard")
    public String donorDashboard(
            HttpSession session,
            Model model) {

        User user =
                (User) session.getAttribute("loggedInUser");

        if (user == null
                || !"DONAR".equalsIgnoreCase(user.getRole())) {

            return "redirect:/login";
        }

        // Fetch all donations of logged-in donor
        List<Donation> allDonations =
                donationRepository
                        .findByDonorEmailIgnoreCaseOrderByIdDesc(
                                user.getEmail());

        // Show only SUCCESS donations in history
        List<Donation> donations = allDonations.stream()
                .filter(d ->
                        "SUCCESS".equalsIgnoreCase(
                                d.getPaymentStatus()))
                .toList();

        // Total donated amount
        double totalDonated = donations.stream()
                .mapToDouble(Donation::getAmount)
                .sum();

        // Successful donation count
        long successfulDonations = donations.size();

        // Campaign names
        Map<Long, String> campaignNames = new HashMap<>();

        for (Donation donation : donations) {

            Campaign campaign = campaignRepository
                    .findById(donation.getCampaignId())
                    .orElse(null);

            if (campaign != null) {

                campaignNames.put(
                        donation.getCampaignId(),
                        campaign.getTitle());

            } else {

                campaignNames.put(
                        donation.getCampaignId(),
                        "Campaign Unavailable");
            }
        }

        model.addAttribute("user", user);
        model.addAttribute("donations", donations);
        model.addAttribute("campaignNames", campaignNames);
        model.addAttribute("totalDonated", totalDonated);
        model.addAttribute("successfulDonations",
                successfulDonations);

        return "donor-dashboard";
    }

    // ================= DONATION RECEIPT =================

    @GetMapping("/donation-receipt/{id}")
    public String donationReceipt(
            @PathVariable Long id,
            HttpSession session,
            Model model) {

        User user =
                (User) session.getAttribute("loggedInUser");

        if (user == null
                || !"DONAR".equalsIgnoreCase(user.getRole())) {

            return "redirect:/login";
        }

        Donation donation = donationRepository
                .findById(id)
                .orElse(null);

        if (donation == null
                || donation.getDonorEmail() == null
                || !donation.getDonorEmail()
                .equalsIgnoreCase(user.getEmail())) {

            return "redirect:/donor-dashboard";
        }

        if (!"SUCCESS".equalsIgnoreCase(
                donation.getPaymentStatus())) {

            return "redirect:/donor-dashboard";
        }

        Campaign campaign = campaignRepository
                .findById(donation.getCampaignId())
                .orElse(null);

        model.addAttribute("user", user);
        model.addAttribute("donation", donation);
        model.addAttribute("campaign", campaign);

        return "donation-receipt";
    }

    // ================= NGO CAMPAIGN DONATION HISTORY =================

    @GetMapping("/campaign-donations")
    public String campaignDonations(
            @RequestParam Long campaignId,
            HttpSession session,
            Model model) {

        User user =
                (User) session.getAttribute("loggedInUser");

        if (user == null
                || !"NGO".equalsIgnoreCase(user.getRole())) {

            return "redirect:/campaigns";
        }

        Campaign campaign = campaignRepository
                .findById(campaignId)
                .orElse(null);

        if (campaign == null) {
            return "redirect:/campaigns";
        }

        if (!user.getEmail().equals(campaign.getNgoEmail())) {
            return "redirect:/my-campaigns";
        }

        model.addAttribute("campaign", campaign);

        // NGO history shows only successful donations
        List<Donation> donations =
                donationRepository.findByCampaignId(campaignId)
                        .stream()
                        .filter(d ->
                                "SUCCESS".equalsIgnoreCase(
                                        d.getPaymentStatus()))
                        .toList();

        model.addAttribute("donations", donations);

        return "campaign-donations";
    }
}
