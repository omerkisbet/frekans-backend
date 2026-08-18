package com.frekans.backend.sos.controller;

import com.frekans.backend.sos.dto.ProvinceMapResponse;
import com.frekans.backend.sos.dto.SosMapPointResponse;
import com.frekans.backend.sos.service.SosMessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/map")
public class SosMapController {
    private final SosMessageService sosMessageService;

    public SosMapController(SosMessageService sosMessageService) {
        this.sosMessageService = sosMessageService;

    }
    @GetMapping("/provinces")
    public List<ProvinceMapResponse> getProvinceMapData() {
        return sosMessageService.getProvinceMapData();
    }
    @GetMapping("/sos")
    public List<SosMapPointResponse>  getSosMapPoint(){
        return sosMessageService.getSosMapPoints();
    }
}//provinces and sos getting api and map watching

