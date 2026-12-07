package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.model.DeviceToken;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {

    private final DeviceTokenRepository deviceRepository;

    public DeviceService(DeviceTokenRepository deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    /** Guarda el token del mòbil per a este usuari. Si ja es coneixia, passa a ser seu. */
    @Transactional
    public void register(User me, String token) {
        DeviceToken device = deviceRepository.findByToken(token).orElseGet(DeviceToken::new);
        device.setToken(token);
        device.setUser(me);
        deviceRepository.save(device);
    }

    /** Només s'esborra si és seu: ningú pot silenciar el mòbil d'un altre. */
    @Transactional
    public void unregister(User me, String token) {
        deviceRepository.findByToken(token)
                .filter(device -> device.getUser().getId().equals(me.getId()))
                .ifPresent(deviceRepository::delete);
    }
}
