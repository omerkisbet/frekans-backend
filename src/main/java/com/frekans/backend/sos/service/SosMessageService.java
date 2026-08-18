package com.frekans.backend.sos.service;

import com.frekans.backend.common.exception.SosMessageNotFoundException;
import com.frekans.backend.sos.dto.CreateSosRequest;
import com.frekans.backend.sos.dto.ProvinceMapResponse;
import com.frekans.backend.sos.dto.SosMapPointResponse;
import com.frekans.backend.sos.dto.SosResponse;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.repository.SosMessageRepository;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
//imports

@Service
public class SosMessageService {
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

    @Transactional(readOnly = true)
    public SosResponse getByMessageId(UUID messageId) {
        return repository.findByMessageId(messageId).map(SosResponse::from).orElseThrow(()->new SosMessageNotFoundException(messageId));
    }
    @Transactional(readOnly = true)
    public List<ProvinceMapResponse> getProvinceMapData(){
        String level;
        var counts = repository.countSosByProvince();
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

            return repository.findAllByOrderByReceivedAtDesc()
                    .stream()
                    .filter(message -> message.getLatitude() !=null &&message.getLongitude()!= null).map(message ->new SosMapPointResponse(message.getMessageId(), message.getLatitude(), message.getLongitude(), message.getType(), message.getPeopleCount(),
                            message.getReceivedAt())).toList();





        }


    }
