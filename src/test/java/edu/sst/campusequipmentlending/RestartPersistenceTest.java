package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileCreateRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileResponse;
import edu.sst.campusequipmentlending.service.EquipmentItemService;
import edu.sst.campusequipmentlending.service.LendingDeskProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RestartPersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void recordsSurviveApplicationRestartOnFileBackedH2() {
        String jdbcUrl = "jdbc:h2:file:" + tempDir.resolve("campus-equipment-lending").toAbsolutePath() + ";DB_CLOSE_DELAY=-1";
        long deskId;
        long itemId;

        try (ConfigurableApplicationContext firstRun = new SpringApplicationBuilder(CampusEquipmentLendingApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + jdbcUrl)) {
            LendingDeskProfileService profileService = firstRun.getBean(LendingDeskProfileService.class);
            EquipmentItemService itemService = firstRun.getBean(EquipmentItemService.class);

            LendingDeskProfileResponse desk = profileService.create(new LendingDeskProfileCreateRequest(
                    "Media Lab Lending Desk",
                    "media-desk@example.test",
                    "Camera and audio equipment",
                    List.of("media")
            ));
            EquipmentItemResponse item = itemService.create(new EquipmentItemCreateRequest(
                    "Camera CAM-014",
                    "Mirrorless camera kit with battery and bag",
                    List.of("camera"),
                    desk.id()
            ));

            deskId = desk.id();
            itemId = item.id();
        }

        try (ConfigurableApplicationContext secondRun = new SpringApplicationBuilder(CampusEquipmentLendingApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + jdbcUrl)) {
            LendingDeskProfileService profileService = secondRun.getBean(LendingDeskProfileService.class);
            EquipmentItemService itemService = secondRun.getBean(EquipmentItemService.class);

            LendingDeskProfileResponse persistedDesk = profileService.findById(deskId);
            assertThat(persistedDesk.name()).isEqualTo("Media Lab Lending Desk");
            assertThat(persistedDesk.email()).isEqualTo("media-desk@example.test");
            assertThat(persistedDesk.tags()).containsExactly("media");

            List<EquipmentItemResponse> items = itemService.findByOwnerId(deskId);
            assertThat(items).hasSize(1);
            assertThat(items.getFirst().id()).isEqualTo(itemId);
            assertThat(items.getFirst().name()).isEqualTo("Camera CAM-014");
            assertThat(items.getFirst().ownerId()).isEqualTo(deskId);
            assertThat(items.getFirst().ownerName()).isEqualTo("Media Lab Lending Desk");
        }
    }
}
