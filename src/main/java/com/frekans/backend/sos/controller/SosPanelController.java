package com.frekans.backend.sos.controller;

import com.frekans.backend.sos.service.SosMessageService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;




@Controller
public class SosPanelController {
    private final SosMessageService sosMessageService;

    public SosPanelController(SosMessageService sosMessageService) {
        this.sosMessageService = sosMessageService;
    }
    @GetMapping("/panel/sos")
    public String listSosMessages(Model model){
        model.addAttribute("sosMessages", sosMessageService.getAll());

        return "sos-list";

    }
    @GetMapping("/panel/map")
    public String listSosMap(){
        return "sos-map";
    }

}
//sos messages watching screen api for only backend