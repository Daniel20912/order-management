package com.danieloliveira.order_management.controller;

import com.danieloliveira.order_management.dto.request.DeviceTokenRequestDTO;
import com.danieloliveira.order_management.service.DeviceTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/device-token")
@RequiredArgsConstructor
public class DeviceTokenController {

    private final DeviceTokenService deviceTokenService;

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saveToken(@Valid @RequestBody DeviceTokenRequestDTO dto) {
        deviceTokenService.saveOrUpdate(dto.getToken());
    }
}
