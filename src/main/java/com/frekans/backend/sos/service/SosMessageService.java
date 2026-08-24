package com.frekans.backend.sos.service;

import com.frekans.backend.common.exception.SosMessageNotFoundException;
import com.frekans.backend.sos.dto.CreateSosRequest;
import com.frekans.backend.sos.dto.ProvinceMapResponse;
import com.frekans.backend.sos.dto.SosMapPointResponse;
import com.frekans.backend.sos.dto.SosResponse;
import com.frekans.backend.sos.dto.SosSummaryResponse;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosStatus;
import com.frekans.backend.sos.repository.SosMessageRepository;
import com.frekans.backend.sos.repository.SosMessageSpecifications;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
//imports

@Service
public class SosMessageService {
    private static final Sort RECEIVED_AT_DESC =Sort.by(Sort.Direction.DESC, "receivedAt");

    private String clearNote(String note) {
        if (note ==null||note.isBlank()) {
            return null;
        }
        return note.trim();
    }
    private final SosMessageRepository repository;
    private final ProvinceResolverService provinceResolverService;

    public SosMessageService(SosMessageRepository repository, ProvinceResolverService provinceResolverService) {
        this.repository =repository;
        this.provinceResolverService =provinceResolverService;
    }
    //functions of sos message service

    @Transactional
    public CreateSosResult create(CreateSosRequest request) {
        var existingMessage =repository.findByMessageId(request.messageId());

        if (existingMessage.isPresent()) {
            return new CreateSosResult(SosResponse.from(existingMessage.get()), false
            );
        }

        SosMessage message =new SosMessage(request.messageId(), request.originDeviceId().trim(), request.type(),
                request.latitude(), request.longitude(), request.peopleCount(), request.batteryLevel(),
                clearNote(request.note()), request.createdAt()
        );
        Short provinceCode =null;

        if (message.getLatitude() !=null &&message.getLongitude() != null) {
            provinceCode =provinceResolverService.resolveProvinceCode(
                    message.getLatitude(),
                    message.getLongitude()
            );
        }

        message.setProvinceCode(provinceCode);


        try {
            SosMessage savedMessage =repository.saveAndFlush(message);

            return new CreateSosResult(SosResponse.from(savedMessage), true
            );
        } catch (DataIntegrityViolationException exception) {
           
            SosMessage existing =repository.findByMessageId(request.messageId()).orElseThrow(() -> exception);
            return new CreateSosResult(SosResponse.from(existing), false
            );
        }
    }

    @Transactional(readOnly = true)
    public List<SosResponse> getAll() {
        return repository.findAllByOrderByReceivedAtDesc().stream().map(SosResponse::from).toList();
    }

    /**
     * Opsiyonel status / provinceCode / since filtreleri. Null olan filtre uygulanmaz
     * ve filtreler birlikte kullanildiginda dogru sekilde birlesir.
     */
    @Transactional(readOnly = true)
    public List<SosResponse> search(SosStatus status, Short provinceCode, Instant since) {
        return repository.findAll(
                SosMessageSpecifications.matching(status, provinceCode, since),
                RECEIVED_AT_DESC
        ).stream().map(SosResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SosResponse getByMessageId(UUID messageId) {
        return repository.findByMessageId(messageId).map(SosResponse::from).orElseThrow(()->new SosMessageNotFoundException(messageId));
    }

    /**
     * ACTIVE -> RESOLVED gecisi. Zaten RESOLVED olan bir kayit icin cagri
     * idempotent no-op'tur: yeni bir yan etki olusmaz ve ilk resolvedAt korunur.
     * Bilinmeyen messageId 404 uretir ve hicbir yan etki birakmaz.
     */
    @Transactional
    public SosResponse resolve(UUID messageId) {
        SosMessage message =repository.findByMessageIdForUpdate(messageId).orElseThrow(()->new SosMessageNotFoundException(messageId));

        //durum degismediyse dirty checking zaten update uretmez.
        //Zaman damgasi PostgreSQL'in sakladigi mikrosaniye hassasiyetine yuvarlanir; boylece
        //gecisi yapan cagri ile sonraki idempotent cagrilar birebir ayni resolvedAt degerini gorur.
        message.resolve(Instant.now().truncatedTo(ChronoUnit.MICROS));

        return SosResponse.from(message);
    }

    @Transactional(readOnly = true)
    public SosSummaryResponse getSummary() {
        return new SosSummaryResponse(
                repository.countByStatus(SosStatus.ACTIVE),
                repository.countByStatus(SosStatus.RESOLVED),
                repository.countByStatusAndUnknownLocation(SosStatus.ACTIVE)
        );
    }
    @Transactional(readOnly = true)
    public List<ProvinceMapResponse> getProvinceMapData(){
        String level;
        //il yogunlugu yalnizca acik operasyonel olaylardan hesaplanir
        var counts = repository.countSosByProvince(SosStatus.ACTIVE);
        List<ProvinceMapResponse> result = new ArrayList<>();
        for (ProvinceSosCount count : counts){
            Long sosCount = count.getSosCount();
            if (sosCount>=10){
                level = "RED";

            }//these level assigned for separating density of sos messages for region by region
            else if (sosCount>=3){
                level = "YELLOW";

            }
            else{
                level = "GREEN";

            }
            new ProvinceMapResponse(count.getProvinceCode(), count.getSosCount(), level
            );
            result.add(
                    new ProvinceMapResponse(count.getProvinceCode(), count.getSosCount(), level)
            );
        }

        return result;

        }
        @Transactional(readOnly = true)
        public List<SosMapPointResponse> getSosMapPoints(){

            //harita yalnizca acik olaylari gosterir; konumu olmayan acik olay gecerlidir ama marker uretmez
            return repository.findByStatusOrderByReceivedAtDesc(SosStatus.ACTIVE)
                    .stream()
                    .filter(SosMessage::hasKnownLocation).map(message ->new SosMapPointResponse(message.getMessageId(), message.getLatitude(), message.getLongitude(), message.getType(), message.getPeopleCount(),
                            message.getReceivedAt())).toList();





        }


    }
