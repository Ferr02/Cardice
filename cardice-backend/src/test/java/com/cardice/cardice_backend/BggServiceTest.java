package com.cardice.cardice_backend;

import com.cardice.cardice_backend.dto.Dtos.BggResult;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.service.BggService;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BggServiceTest {

    private static final String XML = """
            <?xml version="1.0" encoding="utf-8"?>
            <items total="3" termsofuse="https://boardgamegeek.com/xmlapi/termsofuse">
              <item type="boardgame" id="27710"><name type="alternate" value="Catan Card Game"/><yearpublished value="1996"/></item>
              <item type="boardgame" id="13"><name type="primary" value="Catan"/><yearpublished value="1995"/></item>
              <item type="boardgame" id="99"><name type="primary" value="Sense any"/></item>
            </items>
            """;

    @SuppressWarnings("unchecked")
    private static List<BggResult> parse(String xml, String q) throws Exception {
        Method m = BggService.class.getDeclaredMethod("parse", String.class, String.class);
        m.setAccessible(true);
        try {
            return (List<BggResult>) m.invoke(null, xml, q);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    @Test
    void parsesNamesYearsAndPutsExactMatchFirst() throws Exception {
        List<BggResult> r = parse(XML, "catan");
        assertEquals(3, r.size());
        assertEquals(new BggResult(13, "Catan", 1995), r.get(0));
        assertEquals("Catan Card Game", r.get(1).name());
        assertEquals(null, r.get(2).year());
    }

    @Test
    void rejectsDoctypeToPreventXxe() {
        String evil = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><items><item id=\"1\"><name value=\"&e;\"/></item></items>";
        assertThrows(ApiException.class, () -> parse(evil, "x"));
    }

    @Test
    void emptyBodyGivesNoResults() throws Exception {
        assertTrue(parse("", "x").isEmpty());
    }
}
