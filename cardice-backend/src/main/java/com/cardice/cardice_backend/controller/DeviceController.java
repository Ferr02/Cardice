package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.DeviceTokenRequest;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.service.DeviceService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Mòbils on l'usuari rep notificacions push. */
@RestController
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping("/me/devices")
    public void register(@RequestAttribute("currentUser") User me, @Valid @RequestBody DeviceTokenRequest request) {
        deviceService.register(me, request.token());
    }

    @PostMapping("/me/devices/unregister")
    public void unregister(@RequestAttribute("currentUser") User me, @Valid @RequestBody DeviceTokenRequest request) {
        deviceService.unregister(me, request.token());
    }
}
