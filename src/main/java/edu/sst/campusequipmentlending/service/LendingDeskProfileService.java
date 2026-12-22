package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.LendingDeskProfileCreateRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfilePatchRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileReplaceRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileResponse;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class LendingDeskProfileService {

    private final LendingDeskProfileRepository profileRepository;

    public LendingDeskProfileService(LendingDeskProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public LendingDeskProfileResponse create(LendingDeskProfileCreateRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        ensureEmailAvailable(normalizedEmail, null);

        LendingDeskProfile profile = new LendingDeskProfile(
                requireNonBlank(request.name(), "Desk name must not be blank"),
                normalizedEmail,
                requireNonBlank(request.description(), "Description must not be blank"),
                normalizeTags(request.tags())
        );

        return toResponse(saveWithConflictCheck(profile, normalizedEmail));
    }

    public List<LendingDeskProfileResponse> findAll() {
        return profileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public LendingDeskProfileResponse findById(Long id) {
        return toResponse(getProfileOrThrow(id));
    }

    @Transactional
    public LendingDeskProfileResponse replace(Long id, LendingDeskProfileReplaceRequest request) {
        LendingDeskProfile profile = getProfileOrThrow(id);
        String normalizedEmail = normalizeEmail(request.email());
        ensureEmailAvailable(normalizedEmail, id);

        profile.setName(requireNonBlank(request.name(), "Desk name must not be blank"));
        profile.setEmail(normalizedEmail);
        profile.setDescription(requireNonBlank(request.description(), "Description must not be blank"));
        profile.setTags(normalizeTags(request.tags()));

        return toResponse(saveWithConflictCheck(profile, normalizedEmail));
    }

    @Transactional
    public LendingDeskProfileResponse patch(Long id, LendingDeskProfilePatchRequest request) {
        LendingDeskProfile profile = getProfileOrThrow(id);

        if (request.name() != null) {
            profile.setName(requireNonBlank(request.name(), "Desk name must not be blank"));
        }
        if (request.email() != null) {
            String normalizedEmail = normalizeEmail(request.email());
            ensureEmailAvailable(normalizedEmail, id);
            profile.setEmail(normalizedEmail);
        }
        if (request.description() != null) {
            profile.setDescription(requireNonBlank(request.description(), "Description must not be blank"));
        }
        if (request.tags() != null) {
            profile.setTags(normalizeTags(request.tags()));
        }

        return toResponse(saveWithConflictCheck(profile, profile.getEmail()));
    }

    public List<LendingDeskProfileResponse> searchByTag(String tag) {
        String normalizedTag = requireNonBlank(tag, "Tag query parameter must not be blank")
                .toLowerCase(Locale.ROOT);
        return profileRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    private LendingDeskProfile getProfileOrThrow(Long id) {
        return profileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Lending desk profile not found with id: " + id
                ));
    }

    private void ensureEmailAvailable(String normalizedEmail, Long currentId) {
        profileRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(existing -> currentId == null || !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "A lending desk profile with email '" + normalizedEmail + "' already exists"
                    );
                });
    }

    private LendingDeskProfile saveWithConflictCheck(LendingDeskProfile profile, String email) {
        try {
            return profileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A lending desk profile with email '" + email + "' already exists",
                    ex
            );
        }
    }

    private String normalizeEmail(String email) {
        return requireNonBlank(email, "Contact email must not be blank").toLowerCase(Locale.ROOT);
    }

    private String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one category tag is required");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : rawTags) {
            normalized.add(requireNonBlank(tag, "Tag must not be blank").toLowerCase(Locale.ROOT));
        }
        return normalized;
    }

    private LendingDeskProfileResponse toResponse(LendingDeskProfile profile) {
        return new LendingDeskProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                profile.getTags().stream().sorted().toList()
        );
    }
}
