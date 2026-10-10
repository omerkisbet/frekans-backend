package com.frekans.backend.sos.service;

import com.frekans.backend.common.exception.SosMessageNotFoundException;
import com.frekans.backend.sos.dto.*;
import com.frekans.backend.sos.entity.SafetyStatus;
import com.frekans.backend.sos.entity.SosMessage;
import com.frekans.backend.sos.entity.SosTriggerType;
import com.frekans.backend.sos.entity.SosType;
import com.frekans.backend.sos.repository.SosMessageRepository;
import com.frekans.backend.sos.repository.projection.ProvinceSosCount;
import com.frekans.backend.security.signature.SosSignaturePayloadV1;
import com.frekans.backend.security.signature.SosSignatureVerificationService;
import com.frekans.backend.security.signature.SosSignatureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
//imports

@Service
public class SosMessageService {
    private String clearNote(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return note.trim();
    }

    private final SosMessageRepository repository;
    private final ProvinceResolverService provinceResolverService;
    private final SosSignatureVerificationService signatureVerificationService;

    public SosMessageService(
            SosMessageRepository repository,
            ProvinceResolverService provinceResolverService,
            SosSignatureVerificationService signatureVerificationService
    ) {
        this.repository = repository;
        this.provinceResolverService = provinceResolverService;
        this.signatureVerificationService = signatureVerificationService;
    }
    //functions of sos message service

    @Transactional
    public CreateSosResult create(CreateSosRequest request) {

        /*
         * ====================================================
         * SIGNED SOS V1 SECURITY GATE
         * ====================================================
         *
         * Database'e herhangi bir SOS yazilmadan once:
         *
         * 1. signatureVersion kontrol edilir.
         * 2. Temporal metadata kontrol edilir.
         * 3. Canonical V1 payload yeniden uretilir.
         * 4. Kayitli origin public key ile ECDSA dogrulanir.
         *
         * hopCount ve copyCount imzali payload'a dahil degildir.
         */
        if (request.signatureVersion() == null ||
                request.signatureVersion() != 1) {

            throw new SosSignatureException(
                    "Unsupported SOS signature version"
            );
        }
        SosTriggerType triggerType =
                request.triggerType() == null
                        ? SosTriggerType.MANUAL
                        : request.triggerType();

        SafetyStatus safetyStatus =
                request.safetyStatus() == null
                        ? SafetyStatus.UNKNOWN
                        : request.safetyStatus();

        if (request.signatureVersion() == 1) {

            if (triggerType != SosTriggerType.MANUAL ||
                    safetyStatus != SafetyStatus.UNKNOWN ||
                    request.incidentId() != null) {

                throw new IllegalArgumentException(
                        "Smart SOS metadata requires signatureVersion 2"
                );
            }
        }



        if (request.createdAt() == null ||
                request.expiresAt() == null) {

            throw new SosSignatureException(
                    "SOS temporal metadata is required"
            );
        }

        if (!request.expiresAt()
                .isAfter(request.createdAt())) {

            throw new SosSignatureException(
                    "SOS expiresAt must be after createdAt"
            );
        }

        Instant verificationTime = Instant.now();

        if (request.expiresAt()
                .isBefore(verificationTime)) {

            throw new SosSignatureException(
                    "SOS payload has expired"
            );
        }

        String normalizedDeviceId =
                request.originDeviceId().trim();

        String normalizedNote =
                clearNote(request.note());

        SosSignaturePayloadV1.Payload signedPayload =
                new SosSignaturePayloadV1.Payload(
                        request.messageId(),
                        normalizedDeviceId,
                        request.type().name(),
                        request.latitude(),
                        request.longitude(),
                        request.peopleCount(),
                        request.batteryLevel(),
                        normalizedNote,
                        request.createdAt(),
                        request.expiresAt(),
                        request.priority(),
                        request.maxHopCount()
                );

        signatureVerificationService.verifyOrThrow(
                normalizedDeviceId,
                request.keyVersion(),
                signedPayload,
                request.signature()
        );

        Instant signatureVerifiedAt =
                Instant.now();
        SosMessage message =
                new SosMessage(request.messageId(),
                        normalizedDeviceId, request.type(),
                        request.latitude(),
                        request.longitude(),
                        request.peopleCount(),
                        request.batteryLevel(),
                        normalizedNote,
                        request.createdAt()

                );

        Short provinceCode = null;//duplicate sos geldiÃƒâ€Ã…Â¸inde province resolution tekrar ÃƒÆ’Ã‚Â§alÃƒâ€Ã‚Â±Ãƒâ€¦Ã…Â¸acak


        if (message.getLatitude() != null && message.getLongitude() != null) {
            provinceCode = provinceResolverService.resolveProvinceCode(
                    message.getLatitude(),
                    message.getLongitude()
            );
        }

        message.setProvinceCode(provinceCode);
        Integer return_value = this.repository.insertIfAbsent(
                message.getMessageId(),
                message.getOriginDeviceId(),
                message.getType().name(),
                message.getLatitude(),
                message.getLongitude(),
                message.getPeopleCount(),
                message.getBatteryLevel(),
                normalizedNote,
                message.getCreatedAt(),
                message.getProvinceCode(),
                request.keyVersion(),
                request.signatureVersion(),
                request.signature(),
                request.expiresAt(),
                request.priority(),
                request.maxHopCount(),
                true,
                signatureVerifiedAt
        );
        
        Boolean created = null;
        if (return_value ==1){
            System.out.println("Message was sent !!");
            created =true;
        }
        else if(return_value ==0){
            System.out.println("Message was already exist.");
            created = false;
        }
        
        
        Optional<SosMessage> messag2 = repository.findByMessageId(request.messageId());
        SosMessage messag1 = messag2.orElseThrow();
         SosResponse response = (SosResponse.from(messag1));
         CreateSosResult result= new CreateSosResult(response,created);
         return result;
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

    @Transactional(readOnly = true)
    public CreateSosDiagnostics diagnostic_Sos(){
        List<SosMessage> messages = repository.findAllByOrderByReceivedAtDesc();
        Integer total_messages =0;
        Integer total_battery =0;
        Double average_messagesDouble;
        Integer min_battery =100;
        Integer max_battery =0;
        Instant oldest = Instant.MAX;
        Instant newest = Instant.MIN;
        List<SosType> typeList = new ArrayList<>();
        if (messages.size() ==0){
            total_messages =0;
            average_messagesDouble =null;
            oldest = null;
            newest =null;
            min_battery =null;
            max_battery =null;
            return new CreateSosDiagnostics(total_messages,average_messagesDouble,min_battery,max_battery,oldest,newest,typeList);
        }//if repository ==null return total =0 , remains are null
        for(SosMessage message : messages){
            Integer battery_level = message.getBatteryLevel();
            total_battery +=battery_level;
            if (min_battery > battery_level){
                min_battery = battery_level;
            }
            if (max_battery < battery_level){
                max_battery = battery_level;
            }
            Instant create = message.getCreatedAt();
            if (message != null){
                if (create.isBefore(oldest)){
                    oldest =create;

                }
                if (create.isAfter(newest)){
                    newest =create;
                }
            }
            total_messages+=1;




        }
        for(SosMessage message : messages){
            if (total_messages !=0){
                SosType type = message.getType();
                if (!typeList.contains(type)){
                    typeList.add(type);
                }


            }
        }
       
        
        average_messagesDouble = (double)total_battery / total_messages;
        
        System.out.println();
        System.out.println("--------DIAGNOSTÃƒâ€Ã‚Â°CS--------");
        System.out.println("Total messages:"+total_messages);
        System.out.println("Average battery:"+average_messagesDouble);
        System.out.println("Minimum battery:"+min_battery);
        System.out.println("Maximum battery:"+max_battery);
        System.out.println("Oldest message:"+oldest);
        System.out.println("Newest message:"+newest);
        System.out.println("---SOS-TYPES---");
        for(SosType type : typeList){
            System.out.println(""+type);
        }
        return new CreateSosDiagnostics(total_messages,average_messagesDouble,min_battery,max_battery,oldest,newest,typeList);







        }


    }
