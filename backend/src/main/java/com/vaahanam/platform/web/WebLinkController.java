package com.vaahanam.platform.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class WebLinkController {

    @GetMapping({"/link/rapido", "/link/rapido.html"})
    public String rapidoLinkPage() {
        return "forward:/link/rapido/index.html";
    }

    @GetMapping({"/ride/session", "/ride/session.html"})
    public String rideSessionPage() {
        return "forward:/ride/session/index.html";
    }
}
