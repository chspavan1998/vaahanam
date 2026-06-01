package com.vaahanam.providers.rapido;

import com.vaahanam.providers.rapido.dto.RapidoLinkFromCurlRequest;
import com.vaahanam.providers.rapido.dto.RapidoLinkRequest;
import com.vaahanam.providers.rapido.dto.RapidoLinkStatusResponse;
import com.vaahanam.providers.rapido.dto.RapidoOtpVerifyRequest;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/providers/rapido")
@RequiredArgsConstructor
public class RapidoLinkController {

    private final RapidoLinkService rapidoLinkService;

    @PostMapping("/link")
    @Operation(summary = "Link Rapido with token, user id, and optional session headers")
    public RapidoLinkStatusResponse link(@Valid @RequestBody RapidoLinkRequest request) {
        return rapidoLinkService.link(request);
    }

    @PostMapping("/link/curl")
    @Operation(summary = "Link Rapido by pasting a getFareEstimate cURL from Chrome DevTools (captures JWT + x-m headers)")
    public RapidoLinkStatusResponse linkFromCurl(@Valid @RequestBody RapidoLinkFromCurlRequest request) {
        return rapidoLinkService.linkFromCurl(request);
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Link Rapido via OTP (JWT only; add /link/curl afterward for live fare headers)")
    public RapidoLinkStatusResponse linkFromOtp(@Valid @RequestBody RapidoOtpVerifyRequest request) {
        return rapidoLinkService.linkFromOtp(request);
    }

    @GetMapping("/status")
    public RapidoLinkStatusResponse status() {
        return rapidoLinkService.status();
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink() {
        rapidoLinkService.unlink();
    }
}
