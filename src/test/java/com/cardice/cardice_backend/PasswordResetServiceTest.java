package com.cardice.cardice_backend;

import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.model.PasswordResetCode;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.AuthTokenRepository;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;
import com.cardice.cardice_backend.repository.PasswordResetCodeRepository;
import com.cardice.cardice_backend.repository.UserRepository;
import com.cardice.cardice_backend.service.MailService;
import com.cardice.cardice_backend.service.PasswordResetService;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PasswordResetServiceTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final AuthTokenRepository sessions = mock(AuthTokenRepository.class);
    private final DeviceTokenRepository devices = mock(DeviceTokenRepository.class);
    private final MailService mail = mock(MailService.class);
    private final PasswordResetService service = new PasswordResetService(users, codes, sessions, devices, mail);
    private final User user = new User(1, "anna", "anna@example.com");

    private PasswordResetCode code(Instant expiresAt) {
        PasswordResetCode entry = new PasswordResetCode(user, encoder.encode("123456"), expiresAt);
        when(users.findByEmailIgnoreCase("anna@example.com")).thenReturn(Optional.of(user));
        when(codes.findByUser(user)).thenReturn(Optional.of(entry));
        return entry;
    }

    @Test
    void unknownEmailSendsNothing() {
        service.request("ningu@example.com");
        verifyNoInteractions(mail, codes);
    }

    @Test
    void requestSendsSixDigitsAndStoresOnlyTheHash() {
        when(users.findByEmailIgnoreCase("anna@example.com")).thenReturn(Optional.of(user));
        service.request("anna@example.com");

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mail).send(eq("anna@example.com"), any(), text.capture());
        String sent = text.getValue().replaceAll("(?s).*code is: (\\d{6}).*", "$1");
        ArgumentCaptor<PasswordResetCode> saved = ArgumentCaptor.forClass(PasswordResetCode.class);
        verify(codes).save(saved.capture());
        assertTrue(encoder.matches(sent, saved.getValue().getCodeHash()));
    }

    @Test
    void rightCodeChangesPasswordAndClosesSessions() {
        PasswordResetCode entry = code(Instant.now().plusSeconds(60));
        service.reset("anna@example.com", "123456", "nova-contrasenya");

        assertTrue(encoder.matches("nova-contrasenya", user.getPassword()));
        verify(codes).delete(entry);
        verify(sessions).deleteByUser(user);
        verify(devices).deleteByUser(user);
    }

    @Test
    void fifthWrongGuessDiscardsTheCode() {
        PasswordResetCode entry = code(Instant.now().plusSeconds(60));
        for (int i = 0; i < 4; i++) {
            assertThrows(ApiException.class, () -> service.reset("anna@example.com", "000000", "nova-contrasenya"));
        }
        verify(codes, never()).delete(entry);
        assertThrows(ApiException.class, () -> service.reset("anna@example.com", "000000", "nova-contrasenya"));
        verify(codes).delete(entry);
    }

    @Test
    void expiredCodeIsRejected() {
        PasswordResetCode entry = code(Instant.now().minusSeconds(1));
        assertThrows(ApiException.class, () -> service.reset("anna@example.com", "123456", "nova-contrasenya"));
        verify(codes).delete(entry);
        verify(users, never()).save(any());
    }
}
