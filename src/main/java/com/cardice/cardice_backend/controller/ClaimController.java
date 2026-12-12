package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.ClaimDto;
import com.cardice.cardice_backend.dto.Dtos.ClaimRequest;
import com.cardice.cardice_backend.dto.Dtos.InviteDto;
import com.cardice.cardice_backend.dto.Dtos.InvitePreviewDto;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.service.GuestClaimService;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.regex.Pattern;

/** Handing a guest over to an account: invitation link, claim request and the owner's answer. */
@RestController
public class ClaimController {

    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{20,64}");

    private final GuestClaimService service;

    public ClaimController(GuestClaimService service) {
        this.service = service;
    }

    @PostMapping("/me/guests/{id}/invite")
    public InviteDto invite(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        return service.invite(me, id);
    }

    @PostMapping("/me/claims")
    public ClaimDto claim(@RequestAttribute("currentUser") User me, @Valid @RequestBody ClaimRequest request) {
        return service.request(me, request.code());
    }

    @GetMapping("/me/claims")
    public List<ClaimDto> incoming(@RequestAttribute("currentUser") User me) {
        return service.incoming(me);
    }

    @PostMapping("/me/claims/{id}/accept")
    public void accept(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        service.accept(me, id);
    }

    @DeleteMapping("/me/claims/{id}")
    public void reject(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        service.reject(me, id);
    }

    /** Public, no sign-in: what the invitation is for. */
    @GetMapping("/invites/{code}")
    public InvitePreviewDto preview(@PathVariable String code) {
        return service.preview(code);
    }

    /**
     * The page the shared link opens (for example from WhatsApp). It hands over to the app with the cardice://
     * scheme; the code is shown too, so it can be typed in the app if the button does nothing.
     */
    @GetMapping(value = "/claim/{code}", produces = MediaType.TEXT_HTML_VALUE)
    public String landing(@PathVariable String code) {
        if (!CODE.matcher(code).matches()) {
            return page("Invitation not found", "<p>This link is not valid.</p>");
        }
        InvitePreviewDto invite;
        try {
            invite = service.preview(code);
        } catch (RuntimeException e) {
            return page("Invitation not found", "<p>This invitation is invalid or has expired. "
                    + "Ask your friend for a new link.</p>");
        }
        String body = "<p><b>" + escape(invite.ownerName()) + "</b> invited you to take over the matches of <b>"
                + escape(invite.guestName()) + "</b> (" + invite.matches() + " so far).</p>"
                + "<p><a class=\"btn\" href=\"cardice://claim/" + code + "\">Open in Cardice</a></p>"
                + "<p class=\"hint\">Create an account in the app and the matches will be yours. If the button "
                + "does nothing, open Cardice and enter this code under User &rarr; Claim a guest:</p>"
                + "<p><code>" + code + "</code></p>";
        return page("Claim your matches", body);
    }

    private static String page(String title, String body) {
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>Cardice</title><style>"
                + "body{font-family:system-ui,sans-serif;background:#fff5ee;color:#17171c;margin:0;padding:32px 24px;"
                + "max-width:480px;margin:auto}h1{font-size:28px;letter-spacing:-.03em}"
                + ".btn{display:inline-block;background:#ff6b1a;color:#fff;padding:14px 22px;border-radius:999px;"
                + "font-weight:700;text-decoration:none}.hint{color:#6b6b76;font-size:14px}"
                + "code{background:#ffe8da;padding:6px 10px;border-radius:8px;word-break:break-all}"
                + "</style></head><body><h1>" + escape(title) + "</h1>" + body + "</body></html>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
