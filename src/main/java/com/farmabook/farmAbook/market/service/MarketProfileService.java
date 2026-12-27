package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.repository.DistrictRepository;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.market.dto.MarketProfileDTO;
import com.farmabook.farmAbook.market.dto.MarketProfileRequestDTO;
import com.farmabook.farmAbook.market.dto.VerificationRequestDTO;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.entity.MarketVerification;
import com.farmabook.farmAbook.market.enums.VerificationStatus;
import com.farmabook.farmAbook.market.repository.MarketProfileRepository;
import com.farmabook.farmAbook.market.repository.MarketVerificationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** Who trades on the market. Selling needs a farmer profile, buying a verified market profile. */
@Service
public class MarketProfileService {

    private final MarketProfileRepository profileRepository;
    private final MarketVerificationRepository verificationRepository;
    private final FarmerRepository farmerRepository;
    private final FarmerAccessService farmerAccessService;
    private final UserRepository userRepository;
    private final DistrictRepository districtRepository;

    public MarketProfileService(MarketProfileRepository profileRepository,
                                MarketVerificationRepository verificationRepository,
                                FarmerRepository farmerRepository,
                                FarmerAccessService farmerAccessService,
                                UserRepository userRepository,
                                DistrictRepository districtRepository) {
        this.profileRepository = profileRepository;
        this.verificationRepository = verificationRepository;
        this.farmerRepository = farmerRepository;
        this.farmerAccessService = farmerAccessService;
        this.userRepository = userRepository;
        this.districtRepository = districtRepository;
    }

    @Transactional(readOnly = true)
    public MarketProfileDTO getMine(UUID userId) {
        boolean canSell = farmerRepository.findByUser_UserId(userId).isPresent();
        return profileRepository.findById(userId)
                .map(profile -> toDTO(profile, true, canSell))
                .orElseGet(() -> {
                    MarketProfile draft = new MarketProfile();
                    draft.setDisplayName(requireUser(userId).getUsername());
                    return toDTO(draft, false, canSell);
                });
    }

    @Transactional
    public MarketProfileDTO saveMine(UUID userId, MarketProfileRequestDTO dto) {
        MarketProfile profile = profileRepository.findById(userId).orElseGet(() -> newProfile(userId));
        String name = dto.displayName().trim();
        // The verified name must stay the name on the document
        if (profile.isVerified() && !name.equals(profile.getDisplayName())) {
            profile.setVerificationStatus(VerificationStatus.NOT_SUBMITTED);
        }
        profile.setDisplayName(name);
        profile.setBuyerType(dto.buyerType());
        profile.setAddress(FullAddress.require(dto.address()));
        profile.setUpiId(dto.upiId() == null || dto.upiId().isBlank() ? null : dto.upiId());
        District district = districtRepository.findById(dto.districtId())
                .orElseThrow(() -> new ResourceNotFoundException("District not found"));
        profile.setDistrict(district);
        profile.setState(district.getState());
        return toDTO(profileRepository.save(profile), true, farmerRepository.findByUser_UserId(userId).isPresent());
    }

    @Transactional
    public void submitVerification(UUID userId, VerificationRequestDTO dto) {
        MarketProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("Please save your market profile first"));
        if (profile.isVerified()) {
            throw new BusinessRuleException("Your account is already verified");
        }
        MarketVerification verification = verificationRepository.findById(userId).orElseGet(MarketVerification::new);
        verification.setUserId(userId);
        verification.setDocumentType(dto.documentType());
        verification.setDocument(decodeImage(dto.image()));
        verification.setSubmittedAt(LocalDateTime.now());
        verificationRepository.save(verification);
        profile.setVerificationStatus(VerificationStatus.PENDING);
        profile.setVerificationNote(null);
    }

    /** The farmer's profile, created from the farmer details when it is needed the first time. */
    @Transactional
    public MarketProfile requireSeller(UUID userId) {
        Farmer farmer = farmerAccessService.requireFarmer(userId);
        return profileRepository.findById(userId).orElseGet(() -> {
            MarketProfile profile = newProfile(userId);
            profile.setDisplayName(farmer.getName() != null ? farmer.getName() : farmer.getUser().getUsername());
            profile.setDistrict(farmer.getDistrict());
            profile.setState(farmer.getState());
            return profileRepository.save(profile);
        });
    }

    @Transactional(readOnly = true)
    public MarketProfile requireVerifiedBuyer(UUID userId) {
        return profileRepository.findById(userId)
                .filter(MarketProfile::isVerified)
                .orElseThrow(() -> new BusinessRuleException("Please get your account verified before buying"));
    }

    public String nameOf(UUID userId) {
        return requireUser(userId).getUsername();
    }

    public String phoneOf(MarketProfile profile) {
        return requireUser(profile.getUserId()).getPhone();
    }

    static byte[] decodeImage(String base64) {
        return Base64Image.decode(base64)
                .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture"));
    }

    private MarketProfile newProfile(UUID userId) {
        MarketProfile profile = new MarketProfile();
        profile.setUserId(userId);
        return profile;
    }

    private User requireUser(UUID userId) {
        return userRepository.findByUserId(userId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private MarketProfileDTO toDTO(MarketProfile p, boolean exists, boolean canSell) {
        State state = p.getState();
        District district = p.getDistrict();
        return new MarketProfileDTO(exists, canSell, p.getDisplayName(), p.getBuyerType(), p.getAddress(),
                state == null ? null : state.getId(), state == null ? null : state.getNameEn(),
                district == null ? null : district.getId(), district == null ? null : district.getNameEn(),
                p.getUpiId(), p.getVerificationStatus(), p.getVerificationNote(), p.getRating(), p.getRatingCount());
    }
}
