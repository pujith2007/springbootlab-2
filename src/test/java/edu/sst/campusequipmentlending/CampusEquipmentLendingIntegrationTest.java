package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampusEquipmentLendingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EquipmentItemRepository itemRepository;

    @Autowired
    private LendingDeskProfileRepository profileRepository;

    @BeforeEach
    void cleanDatabase() {
        itemRepository.deleteAll();
        profileRepository.deleteAll();
    }

    @Test
    void fullSampleWalkthroughAndCaseInsensitiveTagSearch() throws Exception {
        long deskId = createProfile(
                "Media Lab Lending Desk",
                "media-desk@example.test",
                "Camera and audio equipment",
                "[\"media\", \"MEDIA\", \"audio\"]"
        );

        long itemId = createListing(
                "Camera CAM-014",
                "Mirrorless camera kit with battery and bag",
                "[\"camera\", \"Camera\", \"photo\"]",
                deskId
        );

        mockMvc.perform(get("/api/profiles/search").param("tag", "MeDiA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) deskId)))
                .andExpect(jsonPath("$[0].name", is("Media Lab Lending Desk")))
                .andExpect(jsonPath("$[0].email", is("media-desk@example.test")))
                .andExpect(jsonPath("$[0].tags", containsInAnyOrder("media", "audio")))
                .andExpect(jsonPath("$[0].equipmentItems").doesNotExist());

        mockMvc.perform(get("/api/listings/search").param("tag", "CAMERA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) itemId)))
                .andExpect(jsonPath("$[0].name", is("Camera CAM-014")))
                .andExpect(jsonPath("$[0].ownerId", is((int) deskId)))
                .andExpect(jsonPath("$[0].ownerName", is("Media Lab Lending Desk")))
                .andExpect(jsonPath("$[0].owner").doesNotExist());

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", deskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) itemId)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "nonexistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "cam"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void profileAndListingPutAndPatchPreserveIdsAndHandleExplicitNull() throws Exception {
        long desk1Id = createProfile(
                "Media Lab Lending Desk",
                "media-desk@example.test",
                "Camera and audio equipment",
                "[\"media\"]"
        );
        long desk2Id = createProfile(
                "Maker Lab Desk",
                "maker-desk@example.test",
                "Tools and soldering kits",
                "[\"tools\"]"
        );

        // PUT preserves ID and allows keeping own email (case-insensitive)
        mockMvc.perform(put("/api/profiles/{id}", desk1Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Media Lab Central Desk",
                                  "email": "MEDIA-DESK@example.test",
                                  "description": "Cameras, lenses, and microphones",
                                  "tags": ["media", "audio"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) desk1Id)))
                .andExpect(jsonPath("$.name", is("Media Lab Central Desk")))
                .andExpect(jsonPath("$.email", is("media-desk@example.test")))
                .andExpect(jsonPath("$.description", is("Cameras, lenses, and microphones")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("media", "audio")));

        // PATCH updates one field and treats explicit null as unchanged
        mockMvc.perform(patch("/api/profiles/{id}", desk1Id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Updated equipment summary",
                                  "email": null,
                                  "tags": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) desk1Id)))
                .andExpect(jsonPath("$.name", is("Media Lab Central Desk")))
                .andExpect(jsonPath("$.email", is("media-desk@example.test")))
                .andExpect(jsonPath("$.description", is("Updated equipment summary")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("media", "audio")));

        long itemId = createListing(
                "Camera CAM-014",
                "Mirrorless camera kit with battery and bag",
                "[\"camera\"]",
                desk1Id
        );

        // PATCH transfers owner and preserves other fields; explicit null keeps existing values
        mockMvc.perform(patch("/api/listings/{id}", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": null,
                                  "ownerId": %d
                                }
                                """.formatted(desk2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) itemId)))
                .andExpect(jsonPath("$.name", is("Camera CAM-014")))
                .andExpect(jsonPath("$.description", is("Mirrorless camera kit with battery and bag")))
                .andExpect(jsonPath("$.ownerId", is((int) desk2Id)))
                .andExpect(jsonPath("$.ownerName", is("Maker Lab Desk")));

        // Former owner now exists with 0 listings
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", desk1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // PUT replaces full listing state while preserving ID
        mockMvc.perform(put("/api/listings/{id}", itemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera CAM-014 Pro",
                                  "description": "Updated body with 50mm lens",
                                  "tags": ["camera", "video"],
                                  "ownerId": %d
                                }
                                """.formatted(desk1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) itemId)))
                .andExpect(jsonPath("$.name", is("Camera CAM-014 Pro")))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("camera", "video")))
                .andExpect(jsonPath("$.ownerId", is((int) desk1Id)))
                .andExpect(jsonPath("$.ownerName", is("Media Lab Central Desk")));
    }

    @Test
    void handlesConflictNotFoundAndValidationErrors() throws Exception {
        long deskId = createProfile(
                "Media Lab Lending Desk",
                "media-desk@example.test",
                "Camera and audio equipment",
                "[\"media\"]"
        );
        long secondDeskId = createProfile(
                "Science Lab Desk",
                "science-desk@example.test",
                "Microscopes and sensors",
                "[\"science\"]"
        );

        // Empty list returns empty array
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 409 duplicate email (mixed-case) on POST
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Desk",
                                  "email": "MEDIA-DESK@example.test",
                                  "description": "Should fail",
                                  "tags": ["media"]
                                }
                                """))
                .andExpect(status().isConflict());

        // 409 duplicate email on PUT and PATCH
        mockMvc.perform(put("/api/profiles/{id}", secondDeskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Science Lab Desk",
                                  "email": "media-desk@example.test",
                                  "description": "Microscopes and sensors",
                                  "tags": ["science"]
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/profiles/{id}", secondDeskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "MEDIA-DESK@example.test" }
                                """))
                .andExpect(status().isConflict());

        // 404 missing records and unknown owners
        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Tripod T-1",
                                  "description": "Aluminum tripod",
                                  "tags": ["camera"],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ghost Desk",
                                  "email": "ghost@example.test",
                                  "description": "Missing",
                                  "tags": ["ghost"]
                                }
                                """))
                .andExpect(status().isNotFound());

        // 400 invalid inputs
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "email": "not-an-email",
                                  "description": "Desc",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mic M-1",
                                  "description": "Condenser mic",
                                  "tags": ["   "],
                                  "ownerId": %d
                                }
                                """.formatted(deskId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", deskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   " }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", deskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tags": [] }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isBadRequest());
    }

    private long createProfile(String name, String email, String description, String tagsJson) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "description": "%s",
                                  "tags": %s
                                }
                                """.formatted(name, email, description, tagsJson)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private long createListing(String name, String description, String tagsJson, long ownerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "description": "%s",
                                  "tags": %s,
                                  "ownerId": %d
                                }
                                """.formatted(name, description, tagsJson, ownerId)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
