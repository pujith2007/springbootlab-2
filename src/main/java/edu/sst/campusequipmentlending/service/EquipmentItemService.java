package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemPatchRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemReplaceRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.entity.EquipmentItem;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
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
public class EquipmentItemService {

    private final EquipmentItemRepository itemRepository;
    private final LendingDeskProfileRepository profileRepository;

    public EquipmentItemService(
            EquipmentItemRepository itemRepository,
            LendingDeskProfileRepository profileRepository
    ) {
        this.itemRepository = itemRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional
    public EquipmentItemResponse create(EquipmentItemCreateRequest request) {
        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());

        EquipmentItem item = new EquipmentItem(
                requireNonBlank(request.name(), "Asset name must not be blank"),
                requireNonBlank(request.description(), "Description must not be blank"),
                normalizeTags(request.tags()),
                owner
        );

        return toResponse(itemRepository.save(item));
    }

    public List<EquipmentItemResponse> findAll() {
        return itemRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public EquipmentItemResponse findById(Long id) {
        return toResponse(getItemOrThrow(id));
    }

    @Transactional
    public EquipmentItemResponse replace(Long id, EquipmentItemReplaceRequest request) {
        EquipmentItem item = getItemOrThrow(id);
        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());

        item.setName(requireNonBlank(request.name(), "Asset name must not be blank"));
        item.setDescription(requireNonBlank(request.description(), "Description must not be blank"));
        item.setTags(normalizeTags(request.tags()));
        item.setOwner(owner);

        return toResponse(itemRepository.save(item));
    }

    @Transactional
    public EquipmentItemResponse patch(Long id, EquipmentItemPatchRequest request) {
        EquipmentItem item = getItemOrThrow(id);

        if (request.name() != null) {
            item.setName(requireNonBlank(request.name(), "Asset name must not be blank"));
        }
        if (request.description() != null) {
            item.setDescription(requireNonBlank(request.description(), "Description must not be blank"));
        }
        if (request.tags() != null) {
            item.setTags(normalizeTags(request.tags()));
        }
        if (request.ownerId() != null) {
            item.setOwner(getOwnerOrThrow(request.ownerId()));
        }

        return toResponse(itemRepository.save(item));
    }

    public List<EquipmentItemResponse> searchByTag(String tag) {
        String normalizedTag = requireNonBlank(tag, "Tag query parameter must not be blank")
                .toLowerCase(Locale.ROOT);
        return itemRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EquipmentItemResponse> findByOwnerId(Long ownerId) {
        getOwnerOrThrow(ownerId);
        return itemRepository.findByOwner_Id(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private EquipmentItem getItemOrThrow(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment item not found with id: " + id
                ));
    }

    private LendingDeskProfile getOwnerOrThrow(Long ownerId) {
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Lending desk profile not found with id: " + ownerId
                ));
    }

    private String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one equipment tag is required");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : rawTags) {
            normalized.add(requireNonBlank(tag, "Tag must not be blank").toLowerCase(Locale.ROOT));
        }
        return normalized;
    }

    private EquipmentItemResponse toResponse(EquipmentItem item) {
        return new EquipmentItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getTags().stream().sorted().toList(),
                item.getOwner().getId(),
                item.getOwner().getName()
        );
    }
}
