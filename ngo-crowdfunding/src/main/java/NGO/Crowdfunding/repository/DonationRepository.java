
package NGO.Crowdfunding.repository;

import NGO.Crowdfunding.entity.Donation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DonationRepository extends JpaRepository<Donation, Long> {

    List<Donation> findByCampaignId(Long campaignId);

    List<Donation> findByDonorEmailIgnoreCaseOrderByIdDesc(String donorEmail);

    Optional<Donation> findByRazorpayOrderId(String razorpayOrderId);

    Optional<Donation> findByRazorpayPaymentId(String razorpayPaymentId);
}
