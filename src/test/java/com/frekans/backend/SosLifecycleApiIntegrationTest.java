package com.frekans.backend;

import com.frekans.backend.sos.entity.SosStatus;
import com.frekans.backend.sos.repository.SosMessageRepository;
import com.frekans.backend.sos.service.SosMessageService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * FREQ-BE-002: SOS yasam dongusu, filtreleme ve operasyonel durum yonetimi.
 * BE2-001 ... BE2-014, negatif senaryolar, zorunlu lifecycle senaryosu ve concurrency testi.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class SosLifecycleApiIntegrationTest {

    /** Samsun (55) icine dusen koordinat. */
    private static final double SAMSUN_LATITUDE = 41.2867;
    private static final double SAMSUN_LONGITUDE = 36.3300;
    /** Ankara (6) icine dusen koordinat. */
    private static final double ANKARA_LATITUDE = 39.9334;
    private static final double ANKARA_LONGITUDE = 32.8597;

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SosMessageRepository repository;

    @Autowired
    private SosMessageService sosMessageService;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    // ---------------------------------------------------------------------
    // BE2-001 / BE2-002 : olusturma her zaman ACTIVE
    // ---------------------------------------------------------------------

    @Test
    void be2001_shouldCreateSosWithActiveStatus() throws Exception {
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sosBody(messageId, "BE2-001-DEVICE", "TRAPPED",
                                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:00:00Z")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.resolvedAt").value(nullValue()))
                .andExpect(jsonPath("$.updatedAt").value(notNullValue()));

        var saved = repository.findByMessageId(messageId).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(SosStatus.ACTIVE);
        assertThat(saved.getResolvedAt()).isNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(saved.getReceivedAt());
    }

    @Test
    void be2002_shouldPersistLocationlessSosAsActive() throws Exception {
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sosBody(messageId, "BE2-002-DEVICE", "MEDICAL",
                                null, null, "2026-08-22T09:05:00Z")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(nullValue()))
                .andExpect(jsonPath("$.resolvedAt").value(nullValue()));

        var saved = repository.findByMessageId(messageId).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(SosStatus.ACTIVE);
        assertThat(saved.getProvinceCode()).isNull();
        assertThat(saved.hasKnownLocation()).isFalse();
    }

    // ---------------------------------------------------------------------
    // BE2-003 / BE2-004 / BE2-005 : resolve endpoint
    // ---------------------------------------------------------------------

    @Test
    void be2003_shouldResolveActiveSosAndSetResolvedAt() throws Exception {
        UUID messageId = createSos("BE2-003-DEVICE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:10:00Z");

        var beforeResolve = repository.findByMessageId(messageId).orElseThrow();

        mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageId").value(messageId.toString()))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()));

        var afterResolve = repository.findByMessageId(messageId).orElseThrow();
        assertThat(afterResolve.getStatus()).isEqualTo(SosStatus.RESOLVED);
        assertThat(afterResolve.getResolvedAt()).isNotNull();
        assertThat(afterResolve.getUpdatedAt()).isAfterOrEqualTo(beforeResolve.getUpdatedAt());
        // createdAt / receivedAt lifecycle tarafindan degistirilmez
        assertThat(afterResolve.getCreatedAt()).isEqualTo(beforeResolve.getCreatedAt());
        assertThat(afterResolve.getReceivedAt()).isEqualTo(beforeResolve.getReceivedAt());
    }

    @Test
    void be2003_shouldResolveLocationlessSos() throws Exception {
        UUID messageId = createSos("BE2-003-LOCATIONLESS", "MEDICAL",
                null, null, "2026-08-22T09:12:00Z");

        mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()))
                .andExpect(jsonPath("$.latitude").value(nullValue()))
                .andExpect(jsonPath("$.longitude").value(nullValue()));

        // konumsuz RESOLVED olay GET ile dogru sekilde okunabilmeli
        mockMvc.perform(get("/api/sos/{messageId}", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()))
                .andExpect(jsonPath("$.latitude").value(nullValue()));
    }

    @Test
    void be2004_shouldTreatRepeatedResolveAsIdempotentNoOp() throws Exception {
        UUID messageId = createSos("BE2-004-DEVICE", "FIRE",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:15:00Z");

        mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                .andExpect(status().isOk());

        var firstState = repository.findByMessageId(messageId).orElseThrow();
        Instant firstResolvedAt = firstState.getResolvedAt();
        Instant firstUpdatedAt = firstState.getUpdatedAt();
        assertThat(firstResolvedAt).isNotNull();

        String firstJsonResolvedAt = null;

        for (int attempt = 0; attempt < 5; attempt++) {
            String body = mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("RESOLVED"))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();

            //JsonPath.read generic doner; String.valueOf(char[]) overload'una dusmemesi icin Object'e aliyoruz
            Object rawResolvedAt = JsonPath.read(body, "$.resolvedAt");
            String jsonResolvedAt = String.valueOf(rawResolvedAt);

            if (firstJsonResolvedAt == null) {
                firstJsonResolvedAt = jsonResolvedAt;
            }

            // tekrar eden resolve cagrisi orijinal resolvedAt degerini degistirmemeli
            assertThat(jsonResolvedAt).isEqualTo(firstJsonResolvedAt);
        }

        var finalState = repository.findByMessageId(messageId).orElseThrow();
        assertThat(finalState.getStatus()).isEqualTo(SosStatus.RESOLVED);
        assertThat(finalState.getResolvedAt()).isEqualTo(firstResolvedAt);
        assertThat(finalState.getUpdatedAt()).isEqualTo(firstUpdatedAt);
        // ek yan etki olusmamali
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void be2005_shouldReturnNotFoundForUnknownMessageIdWithoutSideEffect() throws Exception {
        UUID knownMessageId = createSos("BE2-005-DEVICE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:20:00Z");
        UUID unknownMessageId = UUID.randomUUID();

        mockMvc.perform(patch("/api/sos/{messageId}/resolve", unknownMessageId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findByMessageId(unknownMessageId)).isEmpty();
        assertThat(repository.findByMessageId(knownMessageId).orElseThrow().getStatus())
                .isEqualTo(SosStatus.ACTIVE);
    }

    // ---------------------------------------------------------------------
    // BE2-006 ... BE2-010 : filtreleme
    // ---------------------------------------------------------------------

    @Test
    void be2006_and_be2007_shouldFilterByStatus() throws Exception {
        UUID activeId = createSos("BE2-006-ACTIVE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:25:00Z");
        UUID resolvedId = createSos("BE2-006-RESOLVED", "MEDICAL",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T09:26:00Z");
        resolve(resolvedId);

        mockMvc.perform(get("/api/sos").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(activeId.toString()))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));

        mockMvc.perform(get("/api/sos").param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(resolvedId.toString()))
                .andExpect(jsonPath("$[0].status").value("RESOLVED"));

        // filtresiz cagri tum kayitlari dondurmeye devam eder
        mockMvc.perform(get("/api/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void be2008_shouldFilterByProvinceCode() throws Exception {
        UUID samsunId = createSos("BE2-008-SAMSUN", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:30:00Z");
        UUID ankaraId = createSos("BE2-008-ANKARA", "MEDICAL",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T09:31:00Z");
        createSos("BE2-008-LOCATIONLESS", "OTHER",
                null, null, "2026-08-22T09:32:00Z");

        assertThat(repository.findByMessageId(samsunId).orElseThrow().getProvinceCode())
                .isEqualTo((short) 55);
        assertThat(repository.findByMessageId(ankaraId).orElseThrow().getProvinceCode())
                .isEqualTo((short) 6);

        mockMvc.perform(get("/api/sos").param("provinceCode", "55"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(samsunId.toString()));

        mockMvc.perform(get("/api/sos").param("provinceCode", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(ankaraId.toString()));

        // hicbir kaydin bulunmadigi il kodu bos liste dondurur
        mockMvc.perform(get("/api/sos").param("provinceCode", "34"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void be2009_shouldFilterBySinceUsingReceivedAt() throws Exception {
        UUID firstId = createSos("BE2-009-FIRST", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:35:00Z");
        UUID secondId = createSos("BE2-009-SECOND", "MEDICAL",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T09:36:00Z");
        UUID thirdId = createSos("BE2-009-THIRD", "FIRE",
                null, null, "2026-08-22T09:37:00Z");

        // since semantigi receivedAt uzerinden calisir; sinir degeri dahildir.
        // Kalici (mikrosaniyeye yuvarlanmis) degeri kullaniyoruz ki sinir kaydi disarida kalmasin.
        Instant firstReceivedAt = repository.findByMessageId(firstId).orElseThrow().getReceivedAt();
        Instant secondReceivedAt = repository.findByMessageId(secondId).orElseThrow().getReceivedAt();
        assertThat(firstReceivedAt).isBefore(secondReceivedAt);

        mockMvc.perform(get("/api/sos").param("since", secondReceivedAt.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].messageId").value(thirdId.toString()))
                .andExpect(jsonPath("$[1].messageId").value(secondId.toString()));

        // gelecekteki bir sinir hicbir kaydi dondurmez
        mockMvc.perform(get("/api/sos").param("since", Instant.now().plusSeconds(3600).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // cok eski bir sinir tum kayitlari dondurur
        mockMvc.perform(get("/api/sos").param("since", "2000-01-01T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void be2010_shouldComposeStatusProvinceCodeAndSinceFilters() throws Exception {
        // pencere disinda kalan, Samsun'da ve hala acik olan kayit
        UUID outsideWindowId = createSos("BE2-010-OLD-SAMSUN-ACTIVE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:40:00Z");

        UUID matchingId = createSos("BE2-010-MATCH", "MEDICAL",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:41:00Z");

        Instant outsideWindowReceivedAt =
                repository.findByMessageId(outsideWindowId).orElseThrow().getReceivedAt();
        Instant windowStart =
                repository.findByMessageId(matchingId).orElseThrow().getReceivedAt();
        assertThat(outsideWindowReceivedAt).isBefore(windowStart);

        UUID sameWindowButResolvedId = createSos("BE2-010-RESOLVED", "FIRE",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:42:00Z");
        createSos("BE2-010-OTHER-PROVINCE", "OTHER",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T09:43:00Z");

        resolve(sameWindowButResolvedId);

        // status + provinceCode + since birlikte dogru sekilde birlesir
        mockMvc.perform(get("/api/sos")
                        .param("status", "ACTIVE")
                        .param("provinceCode", "55")
                        .param("since", windowStart.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(matchingId.toString()))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));

        // ayni pencerede RESOLVED filtresi yalnizca cozulmus kaydi dondurur
        mockMvc.perform(get("/api/sos")
                        .param("status", "RESOLVED")
                        .param("provinceCode", "55")
                        .param("since", windowStart.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(sameWindowButResolvedId.toString()));

        // yalnizca status + provinceCode: pencere disindaki acik kayit da gelir
        mockMvc.perform(get("/api/sos")
                        .param("status", "ACTIVE")
                        .param("provinceCode", "55"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ---------------------------------------------------------------------
    // BE2-011 / BE2-012 / BE2-013 : harita ve il yogunlugu
    // ---------------------------------------------------------------------

    @Test
    void be2011_shouldExcludeResolvedSosFromMapPoints() throws Exception {
        UUID activeId = createSos("BE2-011-ACTIVE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:45:00Z");
        UUID resolvedId = createSos("BE2-011-RESOLVED", "MEDICAL",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T09:46:00Z");

        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        resolve(resolvedId);

        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(activeId.toString()));

        // cozulmus kayit tarihsel olarak silinmez
        assertThat(repository.findByMessageId(resolvedId)).isPresent();
        mockMvc.perform(get("/api/sos/{messageId}", resolvedId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void be2012_shouldExcludeResolvedSosFromProvinceAggregation() throws Exception {
        List<UUID> samsunIds = new ArrayList<>();

        for (int index = 0; index < 10; index++) {
            samsunIds.add(createSos("BE2-012-DEVICE-" + index, "TRAPPED",
                    SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T09:50:00Z"));
        }

        // 10 acik kayit -> RED
        mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].sosCount").value(10))
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].level").value("RED"));

        // 8 tanesi cozulur -> operasyonel olarak 2 aktif olay kalir
        for (int index = 0; index < 8; index++) {
            resolve(samsunIds.get(index));
        }

        mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].sosCount").value(2))
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].level").value("GREEN"));

        // kayitlar tarihsel olarak durmaya devam eder
        assertThat(repository.count()).isEqualTo(10);
        assertThat(repository.countByStatus(SosStatus.RESOLVED)).isEqualTo(8);
        assertThat(repository.countByStatus(SosStatus.ACTIVE)).isEqualTo(2);

        // kalan 2 kayit da cozulunce il aktif yogunluktan tamamen dusar
        resolve(samsunIds.get(8));
        resolve(samsunIds.get(9));

        mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void be2013_shouldKeepActiveLocationlessSosAsIncidentWithoutMapMarker() throws Exception {
        UUID locationlessId = createSos("BE2-013-LOCATIONLESS", "TRAPPED",
                null, null, "2026-08-22T09:55:00Z");

        // olay listede ve tekil GET'te mevcut
        mockMvc.perform(get("/api/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(locationlessId.toString()))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));

        mockMvc.perform(get("/api/sos/{messageId}", locationlessId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/sos").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // fakat haritada marker uretmez ve NPE/500 olusmaz
        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // ozet metriginden dusmez
        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(1))
                .andExpect(jsonPath("$.resolvedSos").value(0))
                .andExpect(jsonPath("$.activeUnknownLocation").value(1));
    }

    // ---------------------------------------------------------------------
    // BE2-014 : messageId idempotency regresyonu
    // ---------------------------------------------------------------------

    @Test
    void be2014_shouldKeepMessageIdIdempotencyAndNotReopenResolvedSos() throws Exception {
        UUID messageId = UUID.randomUUID();
        String body = sosBody(messageId, "BE2-014-RELAY", "FIRE",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T10:00:00Z");

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // ayni SOS relay nedeniyle tekrar ulasirsa yeni kayit olusmaz
        for (int attempt = 0; attempt < 10; attempt++) {
            mockMvc.perform(post("/api/sos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.messageId").value(messageId.toString()))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
        }

        assertThat(repository.count()).isEqualTo(1);

        resolve(messageId);
        Instant resolvedAt = repository.findByMessageId(messageId).orElseThrow().getResolvedAt();
        assertThat(resolvedAt).isNotNull();

        // cozulmus bir SOS'un relay tekrari olayi yeniden acmaz
        for (int attempt = 0; attempt < 10; attempt++) {
            mockMvc.perform(post("/api/sos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("RESOLVED"));
        }

        var finalState = repository.findByMessageId(messageId).orElseThrow();
        assertThat(repository.count()).isEqualTo(1);
        assertThat(finalState.getStatus()).isEqualTo(SosStatus.RESOLVED);
        assertThat(finalState.getResolvedAt()).isEqualTo(resolvedAt);
    }

    // ---------------------------------------------------------------------
    // Operasyonel ozet metrigi
    // ---------------------------------------------------------------------

    @Test
    void shouldExposeOperationalSummary() throws Exception {
        UUID geolocatedToResolve = createSos("SUMMARY-GEO-1", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T10:05:00Z");
        createSos("SUMMARY-GEO-2", "MEDICAL",
                ANKARA_LATITUDE, ANKARA_LONGITUDE, "2026-08-22T10:06:00Z");
        createSos("SUMMARY-LOCATIONLESS", "FIRE",
                null, null, "2026-08-22T10:07:00Z");
        // yalnizca enlemi bilinen kayit da normal bir marker olarak gosterilemez
        createSos("SUMMARY-PARTIAL", "OTHER",
                ANKARA_LATITUDE, null, "2026-08-22T10:08:00Z");

        resolve(geolocatedToResolve);

        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(3))
                .andExpect(jsonPath("$.resolvedSos").value(1))
                .andExpect(jsonPath("$.activeUnknownLocation").value(2));
    }

    @Test
    void shouldReturnZeroedSummaryWhenThereAreNoIncidents() throws Exception {
        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(0))
                .andExpect(jsonPath("$.resolvedSos").value(0))
                .andExpect(jsonPath("$.activeUnknownLocation").value(0));
    }

    // ---------------------------------------------------------------------
    // Negatif senaryolar
    // ---------------------------------------------------------------------

    @Test
    void shouldRejectInvalidStatusFilterWithBadRequest() throws Exception {
        createSos("NEGATIVE-STATUS", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T10:10:00Z");

        mockMvc.perform(get("/api/sos").param("status", "FOO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.status").exists());

        // kucuk/buyuk harf uyusmazligi da 500 degil 400 uretir
        mockMvc.perform(get("/api/sos").param("status", "active"))
                .andExpect(status().isBadRequest());

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void shouldRejectMalformedSinceWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/sos").param("since", "not-a-timestamp"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.since").exists());

        mockMvc.perform(get("/api/sos").param("since", "2026-13-45T99:99:99Z"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMalformedProvinceCodeWithBadRequest() throws Exception {
        mockMvc.perform(get("/api/sos").param("provinceCode", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.provinceCode").exists());
    }

    @Test
    void shouldRejectMalformedMessageIdOnResolveWithBadRequest() throws Exception {
        mockMvc.perform(patch("/api/sos/{messageId}/resolve", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        assertThat(repository.count()).isZero();
    }

    @Test
    void shouldNotFailWithServerErrorOnMapAndSummaryPathsWhenLocationIsUnknown() throws Exception {
        UUID locationlessId = createSos("NULL-SAFE-LOCATIONLESS", "TRAPPED",
                null, null, "2026-08-22T10:15:00Z");
        createSos("NULL-SAFE-PARTIAL", "OTHER",
                null, ANKARA_LONGITUDE, "2026-08-22T10:16:00Z");

        mockMvc.perform(get("/api/map/sos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/map/provinces")).andExpect(status().isOk());
        mockMvc.perform(get("/api/sos/summary")).andExpect(status().isOk());
        mockMvc.perform(get("/api/sos").param("status", "ACTIVE")).andExpect(status().isOk());
        mockMvc.perform(get("/panel/sos")).andExpect(status().isOk());
        mockMvc.perform(get("/panel/map")).andExpect(status().isOk());

        // konumsuz bir olayin resolve edilmesi de NPE/500 uretmez
        resolve(locationlessId);

        mockMvc.perform(get("/api/map/sos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/map/provinces")).andExpect(status().isOk());
        mockMvc.perform(get("/panel/sos")).andExpect(status().isOk());
        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(1))
                .andExpect(jsonPath("$.resolvedSos").value(1))
                .andExpect(jsonPath("$.activeUnknownLocation").value(1));
    }

    // ---------------------------------------------------------------------
    // Concurrency: paralel resolve deterministik olmali
    // ---------------------------------------------------------------------

    @Test
    void shouldKeepLifecycleDeterministicUnderParallelResolveCalls() throws Exception {
        UUID messageId = createSos("PARALLEL-RESOLVE", "TRAPPED",
                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T10:20:00Z");

        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Instant>> futures = new ArrayList<>();

        try {
            for (int index = 0; index < threadCount; index++) {
                futures.add(executor.submit(() -> {
                    startSignal.await();
                    // gercek transactional servis + gercek veritabani yolu
                    return sosMessageService.resolve(messageId).resolvedAt();
                }));
            }

            startSignal.countDown();

            Set<Instant> observedResolvedAt = new HashSet<>();

            for (Future<Instant> future : futures) {
                Instant resolvedAt = future.get(60, TimeUnit.SECONDS);
                assertThat(resolvedAt).isNotNull();
                observedResolvedAt.add(resolvedAt);
            }

            // tum paralel cagrilar ayni cozum zamanini gormeli
            assertThat(observedResolvedAt).hasSize(1);

            var finalState = repository.findByMessageId(messageId).orElseThrow();
            assertThat(finalState.getStatus()).isEqualTo(SosStatus.RESOLVED);
            assertThat(finalState.getResolvedAt()).isNotNull();
            assertThat(repository.count()).isEqualTo(1);
            assertThat(repository.countByStatus(SosStatus.ACTIVE)).isZero();
        } finally {
            executor.shutdownNow();
        }
    }

    // ---------------------------------------------------------------------
    // Zorunlu tam yasam dongusu senaryosu
    // ---------------------------------------------------------------------

    @Test
    void shouldRunCompleteOperationalLifecycleScenario() throws Exception {
        // 1) normal, konumlu bir SOS olustur
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sosBody(messageId, "LIFECYCLE-DEVICE", "TRAPPED",
                                SAMSUN_LATITUDE, SAMSUN_LONGITUDE, "2026-08-22T10:30:00Z")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 2) GET ile ACTIVE dogrula
        mockMvc.perform(get("/api/sos/{messageId}", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.resolvedAt").value(nullValue()));

        // 3) /api/map/sos icinde marker olarak gorunmeli
        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].messageId").value(messageId.toString()));

        // 4) il yogunluk/severity durumunu kaydet
        String provincesBeforeResolve = mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].sosCount").value(1))
                .andExpect(jsonPath("$[?(@.provinceCode == 55)].level").value("GREEN"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(provincesBeforeResolve).contains("55");

        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(1))
                .andExpect(jsonPath("$.resolvedSos").value(0))
                .andExpect(jsonPath("$.activeUnknownLocation").value(0));

        // 5) resolve cagrisi
        mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // 6) GET ile RESOLVED + bos olmayan resolvedAt dogrula
        mockMvc.perform(get("/api/sos/{messageId}", messageId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").value(notNullValue()));

        // 7) haritada artik gorunmemeli
        mockMvc.perform(get("/api/map/sos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 8) il yogunlugu bu cozulmus olayi aktif toplamdan dusurmeli
        mockMvc.perform(get("/api/map/provinces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/sos/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeSos").value(0))
                .andExpect(jsonPath("$.resolvedSos").value(1));

        // olay tarihsel kayit olarak korunur
        assertThat(repository.findByMessageId(messageId)).isPresent();
        mockMvc.perform(get("/api/sos").param("status", "RESOLVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ---------------------------------------------------------------------
    // Yardimcilar
    // ---------------------------------------------------------------------

    private UUID createSos(
            String originDeviceId,
            String type,
            Double latitude,
            Double longitude,
            String createdAt
    ) throws Exception {
        UUID messageId = UUID.randomUUID();

        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sosBody(messageId, originDeviceId, type, latitude, longitude, createdAt)))
                .andExpect(status().isCreated());

        return messageId;
    }

    private void resolve(UUID messageId) throws Exception {
        mockMvc.perform(patch("/api/sos/{messageId}/resolve", messageId))
                .andExpect(status().isOk());
    }

    private String sosBody(
            UUID messageId,
            String originDeviceId,
            String type,
            Double latitude,
            Double longitude,
            String createdAt
    ) {
        return """
                {
                  "messageId": "%s",
                  "originDeviceId": "%s",
                  "type": "%s",
                  "latitude": %s,
                  "longitude": %s,
                  "peopleCount": 2,
                  "batteryLevel": 55,
                  "createdAt": "%s"
                }
                """.formatted(
                messageId,
                originDeviceId,
                type,
                latitude == null ? "null" : latitude.toString(),
                longitude == null ? "null" : longitude.toString(),
                createdAt
        );
    }
}
